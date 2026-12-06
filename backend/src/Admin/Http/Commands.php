<?php

declare(strict_types=1);

namespace Ogoh\Admin\Http;

use InvalidArgumentException;
use Ogoh\Admin\AdminAuthMiddleware;
use Ogoh\Admin\Audit;
use Ogoh\Admin\CameraAdmin;
use Ogoh\Clock;
use PDO;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Slim\Exception\HttpBadRequestException;

/** POST forms: camera actions and device blocking. CSRF is checked by AdminAuthMiddleware. */
final class Commands
{
    public function __construct(
        private readonly PDO $pdo,
        private readonly CameraAdmin $cameras,
        private readonly Clock $clock,
    ) {
    }

    /** POST /admin/camera?id=N with action=confirm|reject|edit|lock|unlock|merge */
    public function camera(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $admin = AdminAuthMiddleware::admin($request)['id'];
        $id = (int) ($request->getQueryParams()['id'] ?? 0);
        $form = self::form($request);
        $action = $form['action'] ?? '';
        try {
            $this->apply($admin, $id, $action, $form);
        } catch (InvalidArgumentException $e) {
            throw new HttpBadRequestException($request, $e->getMessage(), $e);
        }

        return $response->withStatus(303)->withHeader('Location', "/admin/camera?id={$id}&ok={$action}");
    }

    /** @param array<string, string> $form */
    private function apply(int $admin, int $id, string $action, array $form): void
    {
        $now = $this->clock->now();
        switch ($action) {
            case 'confirm':
                $this->cameras->confirm($admin, $id, $now);
                break;
            case 'reject':
                $this->cameras->reject($admin, $id, $now);
                break;
            case 'edit':
                $this->cameras->edit($admin, $id, [
                    'type' => $form['type'] ?? '',
                    'speed_limit' => self::optionalInt($form['speed_limit'] ?? ''),
                    'heading' => self::optionalInt($form['heading'] ?? ''),
                ], $now);
                break;
            case 'lock':
            case 'unlock':
                $this->cameras->lock($admin, $id, $action === 'lock', $now);
                break;
            case 'merge':
                $this->cameras->merge($admin, $id, (int) ($form['other'] ?? 0), $now);
                break;
            default:
                throw new InvalidArgumentException("Unknown action {$action}");
        }
    }

    /** POST /admin/devices with id and blocked=0|1 or lab=0|1 (laser learning device, 08 §3.5) */
    public function device(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $form = self::form($request);
        $id = $form['id'] ?? '';
        [$column, $names] = isset($form['lab']) ? ['lab', ['lab_off', 'lab_on']] : ['blocked', ['unblock', 'block']];
        $value = ($form[$column] ?? '') === '1' ? 1 : 0;
        $update = $this->pdo->prepare("UPDATE devices SET {$column} = ? WHERE id = ?");
        $update->execute([$value, $id]);
        if ($update->rowCount() > 0) {
            (new Audit($this->pdo))->log(
                AdminAuthMiddleware::admin($request)['id'],
                $names[$value],
                'device:' . $id,
                [],
                $this->clock->now(),
            );
        }

        return $response->withStatus(303)->withHeader('Location', '/admin/devices');
    }

    /** @return array<string, string> */
    private static function form(ServerRequestInterface $request): array
    {
        $form = [];
        $body = $request->getParsedBody();
        foreach (is_array($body) ? $body : [] as $key => $value) {
            if (is_string($value)) {
                $form[(string) $key] = $value;
            }
        }

        return $form;
    }

    private static function optionalInt(string $value): ?int
    {
        $value = trim($value);

        return $value === '' ? null : (preg_match('/^\d{1,3}$/', $value) === 1 ? (int) $value : -1);
    }
}

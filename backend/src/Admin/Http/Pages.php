<?php

declare(strict_types=1);

namespace Ogoh\Admin\Http;

use Ogoh\Action\Json;
use Ogoh\Admin\AdminAuthMiddleware;
use Ogoh\Admin\AdminQueries;
use Ogoh\Admin\CameraAdmin;
use Ogoh\Admin\View;
use Ogoh\Clock;
use Ogoh\Crash\CrashStore;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Slim\Exception\HttpBadRequestException;
use Slim\Exception\HttpNotFoundException;

/** Read-only admin pages and the map's point feed. */
final class Pages
{
    private const MAX_BOX_DEG = 3.0;
    private const CRASHES = 100;

    public function __construct(
        private readonly AdminQueries $queries,
        private readonly Clock $clock,
        private readonly View $view,
        private readonly CrashStore $crashes,
    ) {
    }

    public function map(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        return $this->page($request, $response, 'map', 'Xarita', []);
    }

    /** GET /admin/api/points?bbox=south,west,north,east */
    public function points(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $bbox = array_map('floatval', explode(',', (string) ($request->getQueryParams()['bbox'] ?? '')));
        if (count($bbox) !== 4 || $bbox[0] >= $bbox[2] || $bbox[1] >= $bbox[3]) {
            throw new HttpBadRequestException($request, 'bbox=south,west,north,east');
        }
        [$south, $west, $north, $east] = $bbox;
        $tooBig = $north - $south > self::MAX_BOX_DEG || $east - $west > self::MAX_BOX_DEG;

        return View::secure(Json::write($response, [
            'points' => $tooBig ? [] : $this->queries->mapPoints($south, $west, $north, $east, $this->clock->now()),
            'zoom_in' => $tooBig,
        ]));
    }

    public function camera(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $id = (int) ($request->getQueryParams()['id'] ?? 0);
        $camera = $this->queries->camera($id);
        if ($camera === null) {
            throw new HttpNotFoundException($request, "Kamera {$id} topilmadi");
        }

        return $this->page($request, $response, 'camera', 'Kamera ' . $id, [
            'camera' => $camera,
            'types' => CameraAdmin::TYPES,
            'notice' => $request->getQueryParams()['ok'] ?? null,
        ]);
    }

    public function queue(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        return $this->page($request, $response, 'queue', "Ko'rib chiqish", [
            'queue' => $this->queries->queue($this->clock->now()),
        ]);
    }

    public function devices(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $blocked = ($request->getQueryParams()['blocked'] ?? '') === '1';

        return $this->page($request, $response, 'devices', 'Qurilmalar', [
            'devices' => $this->queries->devices($blocked),
            'blocked' => $blocked,
        ]);
    }

    public function stats(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        return $this->page($request, $response, 'stats', 'Statistika', [
            'stats' => $this->queries->stats($this->clock->now()),
        ]);
    }

    public function crashes(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $rows = $this->crashes->latest(self::CRASHES);

        return $this->page($request, $response, 'crashes', 'Xatolar', ['rows' => $rows]);
    }

    public function audit(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        return $this->page($request, $response, 'audit', 'Audit', ['rows' => $this->queries->audit()]);
    }

    /** @param array<string, mixed> $vars */
    private function page(
        ServerRequestInterface $request,
        ResponseInterface $response,
        string $section,
        string $title,
        array $vars,
    ): ResponseInterface {
        return $this->view->page(
            $response,
            $section,
            $title,
            $vars + ['section' => $section],
            AdminAuthMiddleware::admin($request),
        );
    }
}

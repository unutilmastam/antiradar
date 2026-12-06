<?php

declare(strict_types=1);

namespace Ogoh\Admin\Http;

use InvalidArgumentException;
use Ogoh\Admin\AdminUsers;
use Ogoh\Admin\Audit;
use Ogoh\Admin\SetupToken;
use Ogoh\Admin\Totp;
use Ogoh\Admin\View;
use Ogoh\Clock;
use Ogoh\Http\RateLimiter;
use PDO;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Slim\Exception\HttpNotFoundException;

/**
 * The first admin without a terminal (docs/SETUP.md §3): open only while no admin exists and
 * the deploy's one-time code is on the server.
 */
final class SetupAction
{
    public function __construct(
        private readonly PDO $pdo,
        private readonly SetupToken $token,
        private readonly RateLimiter $limiter,
        private readonly Clock $clock,
        private readonly View $view,
    ) {
    }

    public function form(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $this->requireOpen($request);

        return $this->view->page($response, 'setup', "Birinchi admin", ['error' => null], null);
    }

    public function create(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $this->requireOpen($request);
        $now = $this->clock->now();
        $ip = (string) ($request->getServerParams()['REMOTE_ADDR'] ?? '');
        if ($this->limiter->hit(LoginAction::ipKey($ip), 'admin-login', $now) !== null) {
            return $this->view->page($response, 'setup', 'Birinchi admin', ['error' => 'limit'], null, 429);
        }
        $body = $request->getParsedBody();
        $field = static fn (string $name): string => is_array($body) && is_string($body[$name] ?? null)
            ? $body[$name]
            : '';
        if (!$this->token->matches($field('code'))) {
            return $this->view->page($response, 'setup', 'Birinchi admin', ['error' => 'code'], null, 403);
        }
        $login = trim($field('login'));
        try {
            $secret = (new AdminUsers($this->pdo))->create($login, $field('password'), $now);
        } catch (InvalidArgumentException $e) {
            return $this->view->page($response, 'setup', 'Birinchi admin', ['error' => $e->getMessage()], null, 400);
        }
        $this->token->consume();
        $id = $this->scalar('SELECT id FROM admin_users WHERE login = ?', [$login]);
        (new Audit($this->pdo))->log($id, 'admin_setup', 'admin:' . $id, [], $now);

        return $this->view->page($response, 'setup_done', 'Admin yaratildi', [
            'login' => $login,
            'secret' => $secret,
            'uri' => Totp::uri($secret, $login),
        ], null);
    }

    private function requireOpen(ServerRequestInterface $request): void
    {
        $admins = $this->scalar('SELECT COUNT(*) FROM admin_users', []);
        if ($admins > 0 || !$this->token->available()) {
            throw new HttpNotFoundException($request);
        }
    }

    /** @param list<string> $params */
    private function scalar(string $sql, array $params): int
    {
        $statement = $this->pdo->prepare($sql);
        $statement->execute($params);

        return (int) $statement->fetchColumn();
    }
}

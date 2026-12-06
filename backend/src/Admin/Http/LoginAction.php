<?php

declare(strict_types=1);

namespace Ogoh\Admin\Http;

use Ogoh\Admin\Audit;
use Ogoh\Admin\Sessions;
use Ogoh\Admin\Totp;
use Ogoh\Admin\View;
use Ogoh\Clock;
use Ogoh\Http\RateLimiter;
use PDO;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

/** Login form, password + TOTP check and logout (docs/04-backend-api.md §5). */
final class LoginAction
{
    public function __construct(
        private readonly PDO $pdo,
        private readonly Sessions $sessions,
        private readonly RateLimiter $limiter,
        private readonly Clock $clock,
        private readonly View $view,
    ) {
    }

    public function form(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        return $this->view->page($response, 'login', 'Kirish', ['error' => null], null);
    }

    public function login(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $now = $this->clock->now();
        $ip = (string) ($request->getServerParams()['REMOTE_ADDR'] ?? '');
        if ($this->limiter->hit(self::ipKey($ip), 'admin-login', $now) !== null) {
            return $this->view->page($response, 'login', 'Kirish', ['error' => 'limit'], null, 429);
        }
        $body = $request->getParsedBody();
        $field = static fn (string $name): string => is_array($body) && is_string($body[$name] ?? null)
            ? trim($body[$name])
            : '';
        $find = $this->pdo->prepare('SELECT id, pass_hash, totp_secret FROM admin_users WHERE login = ?');
        $find->execute([$field('login')]);
        /** @var array{id: int|string, pass_hash: string, totp_secret: string|null}|false $user */
        $user = $find->fetch();
        $ok = $user !== false
            && password_verify($field('password'), $user['pass_hash'])
            && $user['totp_secret'] !== null
            && Totp::verify($user['totp_secret'], $field('code'), $now->getTimestamp());
        if (!$ok) {
            return $this->view->page($response, 'login', 'Kirish', ['error' => 'wrong'], null, 401);
        }
        $id = (int) $user['id'];
        $token = $this->sessions->create($id, $now);
        (new Audit($this->pdo))->log($id, 'login', 'admin:' . $id, [], $now);

        return $response->withStatus(302)
            ->withHeader('Location', '/admin')
            ->withHeader('Set-Cookie', self::cookie($token, Sessions::LIFETIME_S));
    }

    public function logout(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $token = $request->getCookieParams()[Sessions::COOKIE] ?? '';
        if (is_string($token)) {
            $this->sessions->destroy($token);
        }

        return $response->withStatus(302)
            ->withHeader('Location', '/admin/login')
            ->withHeader('Set-Cookie', self::cookie('', 0));
    }

    /** rate_limits keys are 24 chars; the address itself is not stored. */
    public static function ipKey(string $ip): string
    {
        return 'ip_' . substr(hash('sha256', 'admin-login|' . $ip), 0, 21);
    }

    private static function cookie(string $token, int $maxAge): string
    {
        return sprintf(
            '%s=%s; Path=/admin; Max-Age=%d; HttpOnly; Secure; SameSite=Strict',
            Sessions::COOKIE,
            $token,
            $maxAge,
        );
    }
}

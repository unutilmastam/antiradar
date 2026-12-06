<?php

declare(strict_types=1);

namespace Ogoh\Admin;

use DateTimeImmutable;
use PDO;

/**
 * Admin sessions (docs/04-backend-api.md §5): a random token in the cookie, only its SHA-256 in
 * the database, 12 hours.
 */
final class Sessions
{
    public const COOKIE = 'ogoh_admin';
    public const LIFETIME_S = 12 * 3600;

    public function __construct(private readonly PDO $pdo)
    {
    }

    /** @return string the cookie token */
    public function create(int $adminId, DateTimeImmutable $now): string
    {
        $token = bin2hex(random_bytes(32));
        $this->pdo->prepare('DELETE FROM admin_sessions WHERE expires_at < ?')->execute([self::time($now)]);
        $this->pdo->prepare(
            'INSERT INTO admin_sessions (token_hash, admin_id, csrf, created_at, expires_at) VALUES (?, ?, ?, ?, ?)',
        )->execute([
            hash('sha256', $token),
            $adminId,
            bin2hex(random_bytes(16)),
            self::time($now),
            self::time($now->modify('+' . self::LIFETIME_S . ' seconds')),
        ]);

        return $token;
    }

    /** @return array{id: int, login: string, csrf: string}|null */
    public function find(string $token, DateTimeImmutable $now): ?array
    {
        if (preg_match('/^[0-9a-f]{64}$/', $token) !== 1) {
            return null;
        }
        $find = $this->pdo->prepare(
            'SELECT a.id, a.login, s.csrf FROM admin_sessions s JOIN admin_users a ON a.id = s.admin_id'
            . ' WHERE s.token_hash = ? AND s.expires_at > ?',
        );
        $find->execute([hash('sha256', $token), self::time($now)]);
        /** @var array{id: int|string, login: string, csrf: string}|false $row */
        $row = $find->fetch();

        return $row === false ? null : ['id' => (int) $row['id'], 'login' => $row['login'], 'csrf' => $row['csrf']];
    }

    public function destroy(string $token): void
    {
        $this->pdo->prepare('DELETE FROM admin_sessions WHERE token_hash = ?')->execute([hash('sha256', $token)]);
    }

    private static function time(DateTimeImmutable $time): string
    {
        return $time->format('Y-m-d H:i:s');
    }
}

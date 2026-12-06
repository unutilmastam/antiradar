<?php

declare(strict_types=1);

namespace Ogoh\Admin;

use DateTimeImmutable;
use InvalidArgumentException;
use PDO;

/** Admin accounts: bin/admin.php, or the one-time /admin/setup page (SetupAction). */
final class AdminUsers
{
    public const MIN_PASSWORD = 12;

    public function __construct(private readonly PDO $pdo)
    {
    }

    /** @return string the new TOTP secret */
    public function create(string $login, string $password, DateTimeImmutable $now): string
    {
        if (preg_match('/^[a-z0-9_.-]{3,32}$/', $login) !== 1) {
            throw new InvalidArgumentException('Login: 3–32 of a-z 0-9 _ . -');
        }
        self::checkPassword($password);
        $secret = Totp::newSecret();
        $this->pdo->prepare(
            'INSERT INTO admin_users (login, pass_hash, totp_secret, created_at) VALUES (?, ?, ?, ?)',
        )->execute([$login, password_hash($password, PASSWORD_BCRYPT), $secret, $now->format('Y-m-d H:i:s')]);

        return $secret;
    }

    /** New password and a new TOTP secret; every session of the admin ends. */
    public function reset(string $login, string $password): string
    {
        self::checkPassword($password);
        $secret = Totp::newSecret();
        $update = $this->pdo->prepare('UPDATE admin_users SET pass_hash = ?, totp_secret = ? WHERE login = ?');
        $update->execute([password_hash($password, PASSWORD_BCRYPT), $secret, $login]);
        if ($update->rowCount() === 0) {
            throw new InvalidArgumentException("No admin {$login}");
        }
        $this->pdo->prepare(
            'DELETE s FROM admin_sessions s JOIN admin_users a ON a.id = s.admin_id WHERE a.login = ?',
        )->execute([$login]);

        return $secret;
    }

    private static function checkPassword(string $password): void
    {
        if (mb_strlen($password) < self::MIN_PASSWORD) {
            throw new InvalidArgumentException('Password: at least ' . self::MIN_PASSWORD . ' characters');
        }
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Device;

use DateTimeImmutable;
use Ogoh\Security\SecretBox;
use PDO;

/**
 * Device registration and secret lookup (docs/04-backend-api.md §2.1).
 */
final class DeviceRepository
{
    public const INITIAL_TRUST = 0.5;
    private const SECRET_BYTES = 32;
    private const ID_ALPHABET = 'abcdefghijklmnopqrstuvwxyz234567';
    private const ID_RANDOM_CHARS = 22;

    public function __construct(
        private readonly PDO $pdo,
        private readonly SecretBox $box,
    ) {
    }

    /**
     * Registers a new install, or re-keys a known one (the old secret stops working).
     *
     * @return array{device_id: string, secret: string, trust: float}
     */
    public function register(RegisterRequest $request, DateTimeImmutable $now): array
    {
        $secret = random_bytes(self::SECRET_BYTES);
        $time = $now->format('Y-m-d H:i:s');
        $find = $this->pdo->prepare('SELECT id, trust FROM devices WHERE install_id = ?');
        $find->execute([$request->installId]);
        /** @var array{id: string, trust: string}|false $existing */
        $existing = $find->fetch();

        if ($existing !== false) {
            $update = $this->pdo->prepare(
                'UPDATE devices SET secret_enc = ?, os_version = ?, model = ?, head_unit = ?, app_version = ?,'
                . ' last_seen_at = ? WHERE id = ?',
            );
            $update->execute([
                $this->box->encrypt($secret, $existing['id']),
                $request->osVersion,
                $request->model,
                (int) $request->headUnit,
                $request->appVersion,
                $time,
                $existing['id'],
            ]);

            return ['device_id' => $existing['id'], 'secret' => $secret, 'trust' => (float) $existing['trust']];
        }

        $id = self::newId();
        $insert = $this->pdo->prepare(
            'INSERT INTO devices (id, install_id, secret_enc, trust, platform, os_version, model, head_unit,'
            . ' app_version, created_at, last_seen_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)',
        );
        $insert->execute([
            $id,
            $request->installId,
            $this->box->encrypt($secret, $id),
            self::INITIAL_TRUST,
            $request->platform,
            $request->osVersion,
            $request->model,
            (int) $request->headUnit,
            $request->appVersion,
            $time,
            $time,
        ]);

        return ['device_id' => $id, 'secret' => $secret, 'trust' => self::INITIAL_TRUST];
    }

    /** Raw secret of an active device, or null if unknown, blocked or undecryptable. */
    public function secretFor(string $deviceId): ?string
    {
        $find = $this->pdo->prepare('SELECT secret_enc, blocked FROM devices WHERE id = ?');
        $find->execute([$deviceId]);
        /** @var array{secret_enc: string, blocked: int|string}|false $row */
        $row = $find->fetch();
        if ($row === false || (int) $row['blocked'] === 1) {
            return null;
        }

        return $this->box->decrypt($row['secret_enc'], $deviceId);
    }

    /** Updates last_seen_at at most once an hour, to keep writes low on shared hosting. */
    public function touch(string $deviceId, DateTimeImmutable $now): void
    {
        $update = $this->pdo->prepare('UPDATE devices SET last_seen_at = ? WHERE id = ? AND last_seen_at < ?');
        $update->execute([
            $now->format('Y-m-d H:i:s'),
            $deviceId,
            $now->modify('-1 hour')->format('Y-m-d H:i:s'),
        ]);
    }

    /** "d_" + 22 base32 characters (110 random bits), fits CHAR(24). */
    public static function newId(): string
    {
        $id = 'd_';
        $bytes = random_bytes(self::ID_RANDOM_CHARS);
        for ($i = 0; $i < self::ID_RANDOM_CHARS; $i++) {
            $id .= self::ID_ALPHABET[ord($bytes[$i]) & 31];
        }

        return $id;
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Admin;

use DateTimeImmutable;
use PDO;

/** audit_log: every admin change, who and what (docs/04-backend-api.md §5). */
final class Audit
{
    public function __construct(private readonly PDO $pdo)
    {
    }

    /** @param array<string, mixed> $payload */
    public function log(int $adminId, string $action, string $target, array $payload, DateTimeImmutable $now): void
    {
        $this->pdo->prepare(
            'INSERT INTO audit_log (admin_id, action, target, payload, created_at) VALUES (?, ?, ?, ?, ?)',
        )->execute([
            $adminId,
            $action,
            $target,
            json_encode($payload, JSON_UNESCAPED_UNICODE | JSON_THROW_ON_ERROR),
            $now->format('Y-m-d H:i:s'),
        ]);
    }
}

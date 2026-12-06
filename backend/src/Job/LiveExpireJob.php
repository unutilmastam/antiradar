<?php

declare(strict_types=1);

namespace Ogoh\Job;

use DateTimeImmutable;
use PDO;

/** Deletes live events whose time is up (docs/04-backend-api.md §4, every minute). */
final class LiveExpireJob
{
    public function __construct(private readonly PDO $pdo)
    {
    }

    public function run(DateTimeImmutable $now): int
    {
        $delete = $this->pdo->prepare('DELETE FROM live_events WHERE expires_at <= ?');
        $delete->execute([$now->format('Y-m-d H:i:s')]);

        return $delete->rowCount();
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Job;

use DateTimeImmutable;
use Ogoh\Crash\CrashStore;
use PDO;

/**
 * Daily retention (docs/04-backend-api.md §4 `cleanup`, the periods the privacy page promises):
 * braking events 30 days, rate-limit counters and telemetry batch ids 90 days, crash reports 30 days.
 */
final class CleanupJob
{
    public const BRAKE_DAYS = 30;
    public const COUNTER_DAYS = 90;

    public function __construct(private readonly PDO $pdo, private readonly CrashStore $crashes)
    {
    }

    public function run(DateTimeImmutable $now): string
    {
        $brakes = $this->delete('DELETE FROM brake_events WHERE created_at < ?', $now, self::BRAKE_DAYS);
        $limits = $this->delete('DELETE FROM rate_limits WHERE window_start < ?', $now, self::COUNTER_DAYS);
        $batches = $this->delete('DELETE FROM telemetry_batches WHERE created_at < ?', $now, self::COUNTER_DAYS);
        $crashDays = $this->crashes->prune($now);

        return "brake_events {$brakes}, rate_limits {$limits}, telemetry_batches {$batches}, crash days {$crashDays}";
    }

    private function delete(string $sql, DateTimeImmutable $now, int $days): int
    {
        $statement = $this->pdo->prepare($sql);
        $statement->execute([$now->modify("-{$days} days")->format('Y-m-d H:i:s')]);

        return $statement->rowCount();
    }
}

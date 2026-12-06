<?php

declare(strict_types=1);

namespace Ogoh\Http;

use DateTimeImmutable;
use PDO;

/**
 * Fixed-window counters in rate_limits (docs/04-backend-api.md §2.3). Every window of an
 * endpoint is counted; the first one over its limit decides Retry-After.
 */
final class RateLimiter
{
    /** endpoint => list of [bucket, window seconds, limit] */
    public const RULES = [
        'reports' => [['rep_day', 86400, 20], ['rep_20s', 20, 1]],
        'votes' => [['vote_day', 86400, 60]],
        'live' => [['live_30s', 30, 1]],
        'telemetry' => [['tel_hour', 3600, 10]],
        // Keyed by a hash of the IP (LoginAction::ipKey), not a device.
        'admin-login' => [['adm_login', 900, 10]],
        // Keyed by a hash of the IP (CrashAction::ipKey).
        'crash' => [['crash_hour', 3600, 30]],
    ];

    public function __construct(private readonly PDO $pdo)
    {
    }

    /**
     * Counts this request. Returns null when allowed, otherwise [bucket, seconds until the window ends].
     *
     * @return array{0: string, 1: int}|null
     */
    public function hit(string $deviceId, string $endpoint, DateTimeImmutable $now): ?array
    {
        $refused = null;
        foreach (self::RULES[$endpoint] ?? [] as [$bucket, $window, $limit]) {
            $start = intdiv($now->getTimestamp(), $window) * $window;
            $this->pdo->prepare(
                'INSERT INTO rate_limits (device_id, bucket, window_start, count) VALUES (?, ?, ?, 1)'
                . ' ON DUPLICATE KEY UPDATE count = count + 1',
            )->execute([$deviceId, $bucket, gmdate('Y-m-d H:i:s', $start)]);
            $read = $this->pdo->prepare(
                'SELECT count FROM rate_limits WHERE device_id = ? AND bucket = ? AND window_start = ?',
            );
            $read->execute([$deviceId, $bucket, gmdate('Y-m-d H:i:s', $start)]);
            $count = (int) $read->fetchColumn();
            if ($count > $limit && $refused === null) {
                $refused = [$bucket, max(1, $start + $window - $now->getTimestamp())];
            }
        }

        return $refused;
    }
}

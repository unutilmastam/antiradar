<?php

declare(strict_types=1);

namespace Ogoh\Passive;

/** When a cluster becomes a passive candidate, and as what (docs/02-data-pipeline.md §5.3 p.3–6). */
final class CandidateRules
{
    public const MIN_DEVICES = 8;
    public const MIN_DAYS = 3;
    public const MAX_RADIUS_M = 45.0;
    public const MIN_RATIO = 0.35;
    public const MIN_RATIO_AT_SIGNAL = 0.55;
    public const MAX_CONFIDENCE = 0.45;

    /** Braking share of all passes. Every braking event is also a pass, so it never exceeds 1. */
    public static function ratio(ClusterStats $stats, int $passes): float
    {
        return $stats->events / max($passes, $stats->events);
    }

    /** @return string|null camera type, or null when the cluster is not a candidate */
    public static function type(ClusterStats $stats, float $ratio, bool $nearSignal): ?string
    {
        $ok = $stats->devices >= self::MIN_DEVICES
            && $stats->days >= self::MIN_DAYS
            && $stats->radius80M <= self::MAX_RADIUS_M
            && $ratio >= ($nearSignal ? self::MIN_RATIO_AT_SIGNAL : self::MIN_RATIO);
        if (!$ok) {
            return null;
        }

        return $nearSignal ? 'RED_LIGHT' : 'SPEED_FIXED';
    }

    /** Passive evidence alone never reaches ACTIVE (0.70): a driver has to confirm. */
    public static function confidence(ClusterStats $stats): float
    {
        return min(self::MAX_CONFIDENCE, 0.15 + 0.03 * $stats->devices);
    }
}

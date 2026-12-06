<?php

declare(strict_types=1);

namespace Ogoh\Passive;

use Ogoh\Geo\Geo;
use Ogoh\Geo\Geohash;

/** Summary of one cluster: where, which way, how many devices and days, how tight (02 §5.3). */
final class ClusterStats
{
    /** Speed limits the v_min values are matched against (02 §5.3 p.5). */
    private const LIMITS = [40, 50, 60, 70, 80, 90, 100];
    private const LIMIT_TOLERANCE = 5;

    /** @param list<string> $cells geohash7 cells the points fall in */
    public function __construct(
        public readonly float $lat,
        public readonly float $lng,
        public readonly int $heading,
        public readonly int $events,
        public readonly int $devices,
        public readonly int $days,
        public readonly float $radius80M,
        public readonly ?int $limitGuess,
        public readonly array $cells,
    ) {
    }

    /** @param non-empty-list<BrakePoint> $points */
    public static function of(array $points): self
    {
        $n = count($points);
        $lat = array_sum(array_map(static fn (BrakePoint $p): float => $p->lat, $points)) / $n;
        $lng = array_sum(array_map(static fn (BrakePoint $p): float => $p->lng, $points)) / $n;
        $distances = array_map(
            static fn (BrakePoint $p): float => Geo::distanceM($lat, $lng, $p->lat, $p->lng),
            $points,
        );
        sort($distances);
        $cells = [];
        foreach ($points as $p) {
            $cells[Geohash::encode($p->lat, $p->lng)] = true;
        }

        return new self(
            lat: round($lat, 6),
            lng: round($lng, 6),
            heading: self::meanHeading($points),
            events: $n,
            devices: count(array_unique(array_map(static fn (BrakePoint $p): string => $p->deviceId, $points))),
            days: count(array_unique(array_map(static fn (BrakePoint $p): string => $p->day, $points))),
            radius80M: $distances[(int) ceil(0.8 * $n) - 1],
            limitGuess: self::limitGuess($points),
            cells: array_map('strval', array_keys($cells)),
        );
    }

    /** @param non-empty-list<BrakePoint> $points */
    private static function meanHeading(array $points): int
    {
        $x = 0.0;
        $y = 0.0;
        foreach ($points as $p) {
            $x += cos(deg2rad($p->heading));
            $y += sin(deg2rad($p->heading));
        }

        return ((int) round(rad2deg(atan2($y, $x))) + 360) % 360;
    }

    /**
     * The limit most v_min values sit near (±5), if at least half of them do.
     *
     * @param non-empty-list<BrakePoint> $points
     */
    private static function limitGuess(array $points): ?int
    {
        $best = null;
        $bestCount = 0;
        foreach (self::LIMITS as $limit) {
            $count = count(array_filter(
                $points,
                static fn (BrakePoint $p): bool => abs($p->vmin - $limit) <= self::LIMIT_TOLERANCE,
            ));
            if ($count > $bestCount) {
                $best = $limit;
                $bestCount = $count;
            }
        }

        return $bestCount * 2 >= count($points) ? $best : null;
    }
}

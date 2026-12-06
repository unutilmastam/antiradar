<?php

declare(strict_types=1);

namespace Ogoh\Passive;

use Ogoh\Geo\Geo;

/**
 * DBSCAN-like grouping of braking points (docs/02-data-pipeline.md §5.3 p.2): points within
 * 35 m whose headings differ by ≤ 30° are neighbours; a point with ≥ 3 neighbours (itself
 * included) is a core point and grows a cluster; lone points are noise. Pure, no database.
 */
final class Clusterer
{
    public const EPS_M = 35.0;
    public const HEADING_TOLERANCE_DEG = 30.0;
    public const MIN_POINTS = 3;

    private const M_PER_DEG_LAT = 110_540.0;
    private const M_PER_DEG_LNG = 111_320.0;

    /**
     * @param list<BrakePoint> $points
     * @return list<list<BrakePoint>>
     */
    public static function cluster(array $points): array
    {
        if ($points === []) {
            return [];
        }
        $grid = self::grid($points);
        $label = array_fill(0, count($points), -1);
        $clusters = [];
        foreach ($points as $i => $point) {
            if ($label[$i] !== -1) {
                continue;
            }
            $seeds = self::neighbours($i, $points, $grid);
            if (count($seeds) < self::MIN_POINTS) {
                continue;
            }
            $id = count($clusters);
            $clusters[$id] = [];
            $label[$i] = $id;
            $queue = $seeds;
            while ($queue !== []) {
                $j = array_pop($queue);
                if ($label[$j] !== -1 && $label[$j] !== $id) {
                    continue;
                }
                if ($label[$j] === -1) {
                    $label[$j] = $id;
                    $more = self::neighbours($j, $points, $grid);
                    if (count($more) >= self::MIN_POINTS) {
                        array_push($queue, ...$more);
                    }
                }
            }
        }
        foreach ($label as $i => $id) {
            if ($id >= 0) {
                $clusters[$id][] = $points[$i];
            }
        }

        return array_values($clusters);
    }

    /**
     * @param list<BrakePoint> $points
     * @return array<string, list<int>>
     */
    private static function grid(array $points): array
    {
        $grid = [];
        foreach ($points as $i => $point) {
            $grid[self::key(...self::cellOf($point))][] = $i;
        }

        return $grid;
    }

    /** @return array{int, int} */
    private static function cellOf(BrakePoint $point): array
    {
        $y = $point->lat * self::M_PER_DEG_LAT;
        $x = $point->lng * self::M_PER_DEG_LNG * cos(deg2rad($point->lat));

        return [(int) floor($x / self::EPS_M), (int) floor($y / self::EPS_M)];
    }

    private static function key(int $x, int $y): string
    {
        return $x . ':' . $y;
    }

    /**
     * Indexes of points within EPS and heading tolerance of point $i, $i included.
     *
     * @param list<BrakePoint> $points
     * @param array<string, list<int>> $grid
     * @return list<int>
     */
    private static function neighbours(int $i, array $points, array $grid): array
    {
        $p = $points[$i];
        [$cx, $cy] = self::cellOf($p);
        $result = [];
        for ($dx = -1; $dx <= 1; $dx++) {
            for ($dy = -1; $dy <= 1; $dy++) {
                foreach ($grid[self::key($cx + $dx, $cy + $dy)] ?? [] as $j) {
                    $q = $points[$j];
                    if (
                        Geo::angleDiff($p->heading, $q->heading) <= self::HEADING_TOLERANCE_DEG
                        && Geo::distanceM($p->lat, $p->lng, $q->lat, $q->lng) <= self::EPS_M
                    ) {
                        $result[] = $j;
                    }
                }
            }
        }

        return $result;
    }
}

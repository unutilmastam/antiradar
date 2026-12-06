<?php

declare(strict_types=1);

namespace Ogoh\Geo;

/**
 * Geometry shared by import, merge and the client index (docs/05-database.md §1, docs/03 §2).
 */
final class Geo
{
    public const EARTH_RADIUS_M = 6_371_008.8;

    /** Grid cell of 0.01° × 0.01°: FLOOR(lat*100)*100000 + FLOOR(lng*100). */
    public static function cell(float $lat, float $lng): int
    {
        return (int) floor($lat * 100) * 100000 + (int) floor($lng * 100);
    }

    /**
     * The cell and its 8 neighbours.
     *
     * @return list<int>
     */
    public static function cellsAround(float $lat, float $lng): array
    {
        $baseLat = (int) floor($lat * 100);
        $baseLng = (int) floor($lng * 100);
        $cells = [];
        for ($dLat = -1; $dLat <= 1; $dLat++) {
            for ($dLng = -1; $dLng <= 1; $dLng++) {
                $cells[] = ($baseLat + $dLat) * 100000 + $baseLng + $dLng;
            }
        }

        return $cells;
    }

    /** Equirectangular distance in metres; error < 0.1% below 5 km. */
    public static function distanceM(float $lat1, float $lng1, float $lat2, float $lng2): float
    {
        $x = deg2rad($lng2 - $lng1) * cos(deg2rad(($lat1 + $lat2) / 2));
        $y = deg2rad($lat2 - $lat1);

        return sqrt($x * $x + $y * $y) * self::EARTH_RADIUS_M;
    }

    /** Initial bearing from point 1 to point 2, 0..360. */
    public static function bearingDeg(float $lat1, float $lng1, float $lat2, float $lng2): float
    {
        $phi1 = deg2rad($lat1);
        $phi2 = deg2rad($lat2);
        $dLambda = deg2rad($lng2 - $lng1);
        $y = sin($dLambda) * cos($phi2);
        $x = cos($phi1) * sin($phi2) - sin($phi1) * cos($phi2) * cos($dLambda);

        return fmod(rad2deg(atan2($y, $x)) + 360.0, 360.0);
    }

    /** Smallest absolute difference of two headings, 0..180. */
    public static function angleDiff(float $a, float $b): float
    {
        $d = fmod(abs($a - $b), 360.0);

        return $d > 180.0 ? 360.0 - $d : $d;
    }

    /** True when either heading is unknown (two-way) or they differ by at most $toleranceDeg. */
    public static function headingsCompatible(?int $a, ?int $b, float $toleranceDeg): bool
    {
        return $a === null || $b === null || self::angleDiff($a, $b) <= $toleranceDeg;
    }
}

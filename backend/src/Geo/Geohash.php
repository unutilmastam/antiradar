<?php

declare(strict_types=1);

namespace Ogoh\Geo;

/** Geohash and 45° heading sectors for pass counts (docs/02-data-pipeline.md §5.2). */
final class Geohash
{
    private const ALPHABET = '0123456789bcdefghjkmnpqrstuvwxyz';
    public const PATTERN = '/^[0-9b-hjkmnp-z]{7}$/';

    public static function encode(float $lat, float $lng, int $precision = 7): string
    {
        $latRange = [-90.0, 90.0];
        $lngRange = [-180.0, 180.0];
        $hash = '';
        $bits = 0;
        $value = 0;
        $even = true;
        while (strlen($hash) < $precision) {
            if ($even) {
                $mid = ($lngRange[0] + $lngRange[1]) / 2;
                $value = ($value << 1) | ($lng >= $mid ? 1 : 0);
                $lngRange[$lng >= $mid ? 0 : 1] = $mid;
            } else {
                $mid = ($latRange[0] + $latRange[1]) / 2;
                $value = ($value << 1) | ($lat >= $mid ? 1 : 0);
                $latRange[$lat >= $mid ? 0 : 1] = $mid;
            }
            $even = !$even;
            if (++$bits === 5) {
                $hash .= self::ALPHABET[$value];
                $bits = 0;
                $value = 0;
            }
        }

        return $hash;
    }

    /** 0..7: sector 0 is 337.5°..22.5° (north). */
    public static function headingBucket(float $heading): int
    {
        $normalized = fmod(fmod($heading, 360.0) + 360.0, 360.0);

        return (int) floor(fmod($normalized + 22.5, 360.0) / 45.0);
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Region;

/**
 * Countries the service can serve as packs (docs/04-backend-api.md §3.2a). Which ones are live is
 * the COUNTRIES setting; the bounding boxes are coarse and only used to guess a country where no
 * known camera is near, and to let the app suggest the pack for where it is.
 */
final class Countries
{
    public const DEFAULT = 'UZ,RU,KZ,KG,TJ';

    /** ISO code → [south, west, north, east]; ordered small to large, so overlaps pick the smaller. */
    public const BBOX = [
        'KG' => [39.17, 69.25, 43.27, 80.29],
        'TJ' => [36.67, 67.34, 41.05, 75.15],
        'UZ' => [37.17, 55.99, 45.59, 73.15],
        'TM' => [35.12, 52.44, 42.80, 66.70],
        'KZ' => [40.56, 46.49, 55.45, 87.36],
        'RU' => [41.18, 19.60, 81.90, 180.0],
    ];

    /**
     * Known codes from a comma-separated setting, in the given order; the first is the default pack.
     *
     * @return non-empty-list<string>
     */
    public static function parse(string $commaSeparated): array
    {
        $codes = [];
        foreach (explode(',', strtoupper($commaSeparated)) as $code) {
            $code = trim($code);
            if (isset(self::BBOX[$code]) && !in_array($code, $codes, true)) {
                $codes[] = $code;
            }
        }

        return $codes === [] ? ['UZ'] : $codes;
    }

    /**
     * @return array{0: float, 1: float, 2: float, 3: float} [south, west, north, east]
     */
    public static function bbox(string $code): array
    {
        return self::BBOX[$code] ?? throw new \InvalidArgumentException("Unknown country {$code}");
    }

    /** First country whose box holds the point (smaller boxes first), or null. */
    public static function byBox(float $lat, float $lng): ?string
    {
        foreach (self::BBOX as $code => [$south, $west, $north, $east]) {
            if ($lat >= $south && $lat <= $north && $lng >= $west && $lng <= $east) {
                return $code;
            }
        }

        return null;
    }
}

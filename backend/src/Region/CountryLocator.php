<?php

declare(strict_types=1);

namespace Ogoh\Region;

use PDO;

/**
 * Country of a new camera (a driver report or a passive candidate): the country of the nearest
 * camera within ~50 km, which follows real borders as OSM draws them; the coarse boxes only
 * where no camera is near.
 */
final class CountryLocator
{
    private const SEARCH_DEG = 0.45;

    public function __construct(private readonly PDO $pdo)
    {
    }

    public function locate(float $lat, float $lng): ?string
    {
        $find = $this->pdo->prepare(
            'SELECT country FROM cameras WHERE country IS NOT NULL AND lat BETWEEN ? AND ? AND lng BETWEEN ? AND ?'
            . ' ORDER BY POW(lat - ?, 2) + POW((lng - ?) * ?, 2) LIMIT 1',
        );
        $find->execute([
            $lat - self::SEARCH_DEG,
            $lat + self::SEARCH_DEG,
            $lng - self::SEARCH_DEG,
            $lng + self::SEARCH_DEG,
            $lat,
            $lng,
            cos(deg2rad($lat)),
        ]);
        $country = $find->fetchColumn();

        return is_string($country) ? $country : Countries::byBox($lat, $lng);
    }
}

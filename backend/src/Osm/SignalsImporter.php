<?php

declare(strict_types=1);

namespace Ogoh\Osm;

use Ogoh\Geo\Geo;
use PDO;
use Throwable;

/** Replaces `traffic_signals` with the nodes of an Overpass answer (job `osm-signals`). */
final class SignalsImporter
{
    private const CHUNK = 500;

    public function __construct(private readonly PDO $pdo)
    {
    }

    /** @param array<mixed> $overpass */
    public function import(array $overpass): int
    {
        $rows = [];
        foreach (is_array($overpass['elements'] ?? null) ? $overpass['elements'] : [] as $e) {
            if (is_array($e) && ($e['type'] ?? null) === 'node' && is_int($e['id'] ?? null)) {
                $lat = $e['lat'] ?? null;
                $lng = $e['lng'] ?? $e['lon'] ?? null;
                if ((is_float($lat) || is_int($lat)) && (is_float($lng) || is_int($lng))) {
                    $rows[] = [$e['id'], round((float) $lat, 6), round((float) $lng, 6)];
                }
            }
        }
        $this->pdo->beginTransaction();
        try {
            $this->pdo->exec('DELETE FROM traffic_signals');
            foreach (array_chunk($rows, self::CHUNK) as $chunk) {
                $values = [];
                foreach ($chunk as [$id, $lat, $lng]) {
                    array_push($values, $id, $lat, $lng, Geo::cell($lat, $lng));
                }
                $this->pdo->prepare(
                    'INSERT IGNORE INTO traffic_signals (osm_id, lat, lng, cell) VALUES '
                    . implode(',', array_fill(0, count($chunk), '(?, ?, ?, ?)')),
                )->execute($values);
            }
            $this->pdo->commit();
        } catch (Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }

        return count($rows);
    }
}

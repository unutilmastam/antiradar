<?php

declare(strict_types=1);

namespace Ogoh\Job;

use DateTimeImmutable;
use Ogoh\Osm\OsmImporter;
use Ogoh\Osm\OsmParser;
use Ogoh\Osm\OverpassClient;
use Ogoh\Region\OsmArea;
use PDO;
use Throwable;

/**
 * `osm-import` (docs/02-data-pipeline.md §3): one area per run, the one imported longest ago;
 * an area at most once a day, a failed one again after 30 minutes. [$only] (OSM_AREA, for CI and
 * hand runs) imports that area now regardless.
 */
final class OsmImportJob
{
    private const FRESH_S = 20 * 3600;
    private const RETRY_S = 30 * 60;

    /** @param list<OsmArea> $areas */
    public function __construct(
        private readonly PDO $pdo,
        private readonly OverpassClient $client,
        private readonly array $areas,
        private readonly string $only = '',
    ) {
    }

    public function next(DateTimeImmutable $now): ?OsmArea
    {
        $state = [];
        foreach ($this->pdo->query('SELECT area, imported_at, failed_at FROM osm_imports') ?: [] as $row) {
            /** @var array{area: string, imported_at: string|null, failed_at: string|null} $row */
            $state[$row['area']] = $row;
        }
        if ($this->only !== '') {
            foreach ($this->areas as $area) {
                if ($area->id === $this->only) {
                    return $area;
                }
            }

            return null;
        }
        $best = null;
        $bestAt = PHP_INT_MAX;
        foreach ($this->areas as $area) {
            $imported = self::time($state[$area->id]['imported_at'] ?? null);
            $failed = self::time($state[$area->id]['failed_at'] ?? null);
            $due = $now->getTimestamp() - $imported >= self::FRESH_S
                && $now->getTimestamp() - $failed >= self::RETRY_S;
            if ($due && $imported < $bestAt) {
                $best = $area;
                $bestAt = $imported;
            }
        }

        return $best;
    }

    /** @return string log line */
    public function run(DateTimeImmutable $now): string
    {
        $area = $this->next($now);
        if ($area === null) {
            return 'all areas up to date';
        }
        $time = $now->format('Y-m-d H:i:s');
        try {
            $parsed = OsmParser::parse($this->client->fetch($area->query()));
            $stats = (new OsmImporter($this->pdo, $area))->import($parsed, $now);
        } catch (Throwable $e) {
            $this->pdo->prepare(
                'INSERT INTO osm_imports (area, failed_at) VALUES (?, ?) ON DUPLICATE KEY UPDATE failed_at = ?',
            )->execute([$area->id, $time, $time]);
            throw $e;
        }
        $this->pdo->prepare(
            'INSERT INTO osm_imports (area, imported_at, objects) VALUES (?, ?, ?)'
            . ' ON DUPLICATE KEY UPDATE imported_at = VALUES(imported_at), objects = VALUES(objects)',
        )->execute([$area->id, $time, count($parsed['cameras'])]);

        return sprintf('%s: %d objects; %s', $area->id, count($parsed['cameras']), json_encode($stats));
    }

    private static function time(?string $value): int
    {
        return $value === null ? 0 : (int) strtotime($value . ' UTC');
    }
}

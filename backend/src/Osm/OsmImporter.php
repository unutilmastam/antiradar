<?php

declare(strict_types=1);

namespace Ogoh\Osm;

use DateTimeImmutable;
use Ogoh\Camera\Versions;
use Ogoh\Geo\Geo;
use Ogoh\Region\OsmArea;
use PDO;
use RuntimeException;
use Throwable;

/**
 * Merges an OSM import into cameras (docs/02-data-pipeline.md §3, §6.2).
 *
 * - Same osm_id, or an object within 25 m and ±45° → update; otherwise a new CANDIDATE at 0.70
 *   (ACTIVE after the next score run).
 * - Present in OSM: +0.02 at most once a day.
 * - Gone from OSM: −0.10 once, and the osm flag is cleared. Only cameras last seen in the
 *   imported area (cameras.osm_area) can go missing.
 */
final class OsmImporter
{
    public const MERGE_RADIUS_M = 25.0;
    public const MERGE_HEADING_DEG = 45.0;
    public const INITIAL_CONFIDENCE = 0.70;
    public const DAILY_CREDIT = 0.02;
    public const MISSING_PENALTY = -0.10;
    public const FLAG_OSM = 2;
    public const FLAG_LOCKED = 4;

    /** An import with less than half of the known OSM objects is treated as a broken download. */
    private const MIN_KEEP_RATIO = 0.5;

    private int $version = 0;
    private string $time = '';
    private string $dayStart = '';

    /** @var array{created: int, updated: int, credited: int, missing: int, sections: int} */
    private array $stats = ['created' => 0, 'updated' => 0, 'credited' => 0, 'missing' => 0, 'sections' => 0];

    public function __construct(
        private readonly PDO $pdo,
        private readonly OsmArea $area = new OsmArea('UZ', 'UZ'),
    ) {
    }

    /**
     * @param array{cameras: list<OsmCamera>, sections: list<OsmSection>} $import
     * @return array{created: int, updated: int, credited: int, missing: int, sections: int}
     */
    public function import(array $import, DateTimeImmutable $now): array
    {
        $count = $this->pdo->prepare('SELECT COUNT(*) FROM cameras WHERE flags & 2 = 2 AND osm_area = ?');
        $count->execute([$this->area->id]);
        $known = (int) $count->fetchColumn();
        if (count($import['cameras']) < $known * self::MIN_KEEP_RATIO) {
            throw new RuntimeException(sprintf(
                'OSM import has %d objects, %d known: refusing to mark them missing',
                count($import['cameras']),
                $known,
            ));
        }

        $this->time = $now->format('Y-m-d H:i:s');
        $this->dayStart = $now->format('Y-m-d 00:00:00');
        $this->pdo->beginTransaction();
        try {
            $this->version = Versions::next($this->pdo);
            $idsByOsm = [];
            foreach ($import['cameras'] as $camera) {
                $idsByOsm[$camera->osmId] = $this->merge($camera);
            }
            $this->markMissing(array_keys($idsByOsm));
            foreach ($import['sections'] as $section) {
                $this->upsertSection($section, $idsByOsm);
            }
            if (array_sum($this->stats) === 0) {
                $this->pdo->rollBack();
            } else {
                $this->pdo->commit();
            }
        } catch (Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }

        return $this->stats;
    }

    private function merge(OsmCamera $camera): int
    {
        $existing = $this->findByOsmId($camera->osmId) ?? $this->findNearby($camera);
        if ($existing === null) {
            return $this->insert($camera);
        }
        $id = (int) $existing['id'];
        $flags = (int) $existing['flags'];
        if (($flags & self::FLAG_LOCKED) !== 0) {
            // An admin fixed this object by hand (04 §5): the import only keeps it linked.
            return $id;
        }
        $changed = ($flags & self::FLAG_OSM) !== 0 ? [] : ['flags' => $flags | self::FLAG_OSM];
        if ($existing['country'] === null) {
            $changed['country'] = $this->area->country;
        }
        if ($existing['osm_area'] !== $this->area->id) {
            $changed['osm_area'] = $this->area->id;
        }
        if ($existing['osm_id'] === null) {
            $changed['osm_id'] = $camera->osmId;
        }
        // Coordinates and attributes follow OSM only for objects that came from OSM (not driver reports).
        if ((int) $existing['osm_id'] === $camera->osmId) {
            foreach (['lat' => $camera->lat, 'lng' => $camera->lng] as $column => $value) {
                if (abs((float) $existing[$column] - $value) > 0.000001) {
                    $changed[$column] = $value;
                }
            }
            if (isset($changed['lat']) || isset($changed['lng'])) {
                $changed['cell'] = Geo::cell($camera->lat, $camera->lng);
            }
            if ($existing['type'] !== $camera->type) {
                $changed['type'] = $camera->type;
            }
        }
        if ($camera->heading !== null && $existing['heading'] === null) {
            $changed['heading'] = $camera->heading;
        }
        if ($camera->speedLimit !== null && (int) $existing['speed_limit'] !== $camera->speedLimit) {
            $changed['speed_limit'] = $camera->speedLimit;
        }

        $credit = !$this->creditedToday($id);
        if ($changed === [] && !$credit) {
            return $id;
        }
        $sets = [];
        $values = [];
        foreach ($changed as $column => $value) {
            $sets[] = "{$column} = ?";
            $values[] = $value;
        }
        if ($credit) {
            $sets[] = 'confidence = LEAST(1, confidence + ?)';
            $values[] = self::DAILY_CREDIT;
            $this->log($id, self::DAILY_CREDIT, 'osm');
            $this->stats['credited']++;
        }
        if ($changed !== []) {
            $this->stats['updated']++;
        }
        $sets[] = 'version = ?';
        $sets[] = 'updated_at = ?';
        array_push($values, $this->version, $this->time, $id);
        $this->pdo->prepare('UPDATE cameras SET ' . implode(', ', $sets) . ' WHERE id = ?')->execute($values);

        return $id;
    }

    private function insert(OsmCamera $camera): int
    {
        $this->pdo->prepare(
            'INSERT INTO cameras (type, lat, lng, cell, heading, speed_limit, confidence, status, flags, osm_id,'
            . " osm_area, country, version, created_at, updated_at)"
            . " VALUES (?, ?, ?, ?, ?, ?, ?, 'CANDIDATE', ?, ?, ?, ?, ?, ?, ?)",
        )->execute([
            $camera->type,
            $camera->lat,
            $camera->lng,
            Geo::cell($camera->lat, $camera->lng),
            $camera->heading,
            $camera->speedLimit,
            self::INITIAL_CONFIDENCE,
            self::FLAG_OSM,
            $camera->osmId,
            $this->area->id,
            $this->area->country,
            $this->version,
            $this->time,
            $this->time,
        ]);
        $id = (int) $this->pdo->lastInsertId();
        $this->log($id, self::INITIAL_CONFIDENCE, 'osm');
        $this->stats['created']++;

        return $id;
    }

    /**
     * @param list<int> $presentOsmIds
     */
    private function markMissing(array $presentOsmIds): void
    {
        $find = $this->pdo->prepare(
            'SELECT id, osm_id FROM cameras WHERE flags & 2 = 2 AND flags & 4 = 0 AND osm_area = ?',
        );
        $find->execute([$this->area->id]);
        $rows = $find->fetchAll();
        $present = array_flip($presentOsmIds);
        $update = $this->pdo->prepare(
            'UPDATE cameras SET confidence = GREATEST(0, confidence + ?), flags = flags & ~2, version = ?,'
            . ' updated_at = ? WHERE id = ?',
        );
        foreach ($rows as $row) {
            if (isset($present[(int) $row['osm_id']])) {
                continue;
            }
            $update->execute([self::MISSING_PENALTY, $this->version, $this->time, $row['id']]);
            $this->log((int) $row['id'], self::MISSING_PENALTY, 'osm_missing');
            $this->stats['missing']++;
        }
    }

    /**
     * @param array<int, int> $idsByOsm
     */
    private function upsertSection(OsmSection $section, array $idsByOsm): void
    {
        $start = $idsByOsm[$section->startOsmId] ?? null;
        $end = $idsByOsm[$section->endOsmId] ?? null;
        if ($start === null || $end === null || $section->speedLimit === null) {
            return;
        }
        $points = $this->pdo->prepare('SELECT id, lat, lng FROM cameras WHERE id IN (?, ?)');
        $points->execute([$start, $end]);
        $byId = [];
        foreach ($points->fetchAll() as $row) {
            $byId[(int) $row['id']] = $row;
        }
        // Straight line: OSM relations carry no road geometry. Admin corrects it (Phase 10).
        $length = (int) round(Geo::distanceM(
            (float) $byId[$start]['lat'],
            (float) $byId[$start]['lng'],
            (float) $byId[$end]['lat'],
            (float) $byId[$end]['lng'],
        ));
        $find = $this->pdo->prepare(
            'SELECT id, length_m, speed_limit FROM avg_sections WHERE start_id = ? AND end_id = ?',
        );
        $find->execute([$start, $end]);
        $row = $find->fetch();
        if ($row === false) {
            $this->pdo->prepare(
                'INSERT INTO avg_sections (start_id, end_id, length_m, speed_limit, version) VALUES (?, ?, ?, ?, ?)',
            )->execute([$start, $end, $length, $section->speedLimit, $this->version]);
            $this->stats['sections']++;
        } elseif ((int) $row['speed_limit'] !== $section->speedLimit) {
            $this->pdo->prepare('UPDATE avg_sections SET speed_limit = ?, version = ? WHERE id = ?')
                ->execute([$section->speedLimit, $this->version, $row['id']]);
            $this->stats['sections']++;
        }
    }

    /**
     * @return array<string, mixed>|null
     */
    private function findByOsmId(int $osmId): ?array
    {
        $find = $this->pdo->prepare('SELECT * FROM cameras WHERE osm_id = ?');
        $find->execute([$osmId]);
        $row = $find->fetch();

        return $row === false ? null : $row;
    }

    /**
     * Nearest object without an OSM id within 25 m and ±45° (any status, so history is kept).
     *
     * @return array<string, mixed>|null
     */
    private function findNearby(OsmCamera $camera): ?array
    {
        $cells = Geo::cellsAround($camera->lat, $camera->lng);
        $find = $this->pdo->prepare(
            'SELECT * FROM cameras WHERE osm_id IS NULL AND cell IN (' . implode(',', array_fill(0, 9, '?')) . ')',
        );
        $find->execute($cells);
        $best = null;
        $bestDistance = self::MERGE_RADIUS_M;
        foreach ($find->fetchAll() as $row) {
            $distance = Geo::distanceM($camera->lat, $camera->lng, (float) $row['lat'], (float) $row['lng']);
            $heading = $row['heading'] === null ? null : (int) $row['heading'];
            $sameWay = Geo::headingsCompatible($camera->heading, $heading, self::MERGE_HEADING_DEG);
            if ($distance <= $bestDistance && $sameWay) {
                $best = $row;
                $bestDistance = $distance;
            }
        }

        return $best;
    }

    private function creditedToday(int $cameraId): bool
    {
        $find = $this->pdo->prepare(
            "SELECT 1 FROM confidence_log WHERE camera_id = ? AND reason = 'osm' AND created_at >= ? LIMIT 1",
        );
        $find->execute([$cameraId, $this->dayStart]);

        return $find->fetchColumn() !== false;
    }

    private function log(int $cameraId, float $delta, string $reason): void
    {
        $this->pdo->prepare('INSERT INTO confidence_log (camera_id, delta, reason, created_at) VALUES (?, ?, ?, ?)')
            ->execute([$cameraId, $delta, $reason, $this->time]);
    }
}

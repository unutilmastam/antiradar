<?php

declare(strict_types=1);

namespace Ogoh\Job;

use DateTimeImmutable;
use Ogoh\Camera\Versions;
use Ogoh\Geo\Geo;
use Ogoh\Region\CountryLocator;
use Ogoh\Geo\Geohash;
use Ogoh\Passive\BrakePoint;
use Ogoh\Passive\CandidateRules;
use Ogoh\Passive\Clusterer;
use Ogoh\Passive\ClusterStats;
use Ogoh\Report\Nearby;
use Ogoh\Signal\Confidence;
use PDO;
use RuntimeException;
use Throwable;

/**
 * Cron `cluster` (docs/02-data-pipeline.md §5.3): braking events of the last 30 days →
 * clusters → passive candidates. A candidate becomes a CANDIDATE camera (flag 8) so drivers are
 * asked about it, or nudges the object already there by +0.03 a day, never above 0.45.
 * Also writes the candidates as GeoJSON for the admin until the admin panel exists.
 */
final class ClusterJob
{
    public const WINDOW_DAYS = 30;
    public const SIGNAL_RADIUS_M = 60.0;
    public const FLAG_PASSIVE = 8;
    private const MATCH_RADIUS_M = 35.0;
    private const MATCH_HEADING_DEG = 30.0;
    private const DAILY_BOOST = 0.03;

    public function __construct(private readonly PDO $pdo, private readonly string $geojsonPath)
    {
    }

    /** @return array{clusters: int, candidates: int, created: int} */
    public function run(DateTimeImmutable $now): array
    {
        $since = $now->modify('-' . self::WINDOW_DAYS . ' days');
        $clusters = Clusterer::cluster($this->points($since));
        $kept = [];
        $created = 0;
        $features = [];
        foreach ($clusters as $points) {
            $stats = ClusterStats::of($points);
            $ratio = CandidateRules::ratio($stats, $this->passes($stats, $since));
            $type = CandidateRules::type($stats, $ratio, $this->nearSignal($stats));
            if ($type === null) {
                continue;
            }
            [$id, $isNew] = $this->candidate($stats, $type, $ratio, $now);
            $kept[] = $id;
            $created += $isNew ? 1 : 0;
            $features[] = self::feature($id, $stats, $type, $ratio);
        }
        $this->dropOthers($kept);
        $this->writeGeoJson($features, $now);

        return ['clusters' => count($clusters), 'candidates' => count($kept), 'created' => $created];
    }

    /** @return list<BrakePoint> */
    private function points(DateTimeImmutable $since): array
    {
        $find = $this->pdo->prepare(
            'SELECT lat, lng, heading, device_id, DATE(hour_ts) AS day, vmin FROM brake_events WHERE hour_ts >= ?',
        );
        $find->execute([$since->format('Y-m-d H:i:s')]);
        $points = [];
        /**
         * @var array{lat: string, lng: string, heading: int|string, device_id: string, day: string,
         *     vmin: int|string} $r
         */
        foreach ($find->fetchAll() as $r) {
            $points[] = new BrakePoint(
                (float) $r['lat'],
                (float) $r['lng'],
                (int) $r['heading'],
                $r['device_id'],
                $r['day'],
                (int) $r['vmin'],
            );
        }

        return $points;
    }

    private function passes(ClusterStats $stats, DateTimeImmutable $since): int
    {
        $marks = implode(',', array_fill(0, count($stats->cells), '?'));
        $find = $this->pdo->prepare(
            "SELECT COALESCE(SUM(passes), 0) FROM pass_counts WHERE geohash7 IN ({$marks})"
            . ' AND hbucket = ? AND day >= ?',
        );
        $find->execute([...$stats->cells, Geohash::headingBucket($stats->heading), $since->format('Y-m-d')]);

        return (int) $find->fetchColumn();
    }

    private function nearSignal(ClusterStats $stats): bool
    {
        $find = $this->pdo->prepare(
            'SELECT lat, lng FROM traffic_signals WHERE cell IN (' . implode(',', array_fill(0, 9, '?')) . ')',
        );
        $find->execute(Geo::cellsAround($stats->lat, $stats->lng));
        /** @var array{lat: string, lng: string} $s */
        foreach ($find->fetchAll() as $s) {
            $distance = Geo::distanceM($stats->lat, $stats->lng, (float) $s['lat'], (float) $s['lng']);
            if ($distance <= self::SIGNAL_RADIUS_M) {
                return true;
            }
        }

        return false;
    }

    /** @return array{int, bool} candidates_passive id, and whether a new camera was created */
    private function candidate(ClusterStats $stats, string $type, float $ratio, DateTimeImmutable $now): array
    {
        $time = $now->format('Y-m-d H:i:s');
        $this->pdo->beginTransaction();
        try {
            $existing = $this->matchCandidate($stats);
            $cameraId = $existing['camera_id'] ?? null;
            $isNew = false;
            if ($cameraId === null || !$this->cameraAlive((int) $cameraId)) {
                $near = (new Nearby($this->pdo))->camera($stats->lat, $stats->lng, $stats->heading);
                if ($near === null) {
                    $cameraId = $this->createCamera($stats, $type, $now);
                    $isNew = true;
                } else {
                    $cameraId = (int) $near['id'];
                }
            }
            if (!$isNew) {
                $this->boost((int) $cameraId, $now);
            }
            $values = [
                $stats->lat, $stats->lng, $stats->heading, $stats->devices, $stats->days, round($ratio, 3),
                (int) round($stats->radius80M), $stats->limitGuess, $cameraId, $time,
            ];
            if ($existing === null) {
                $this->pdo->prepare(
                    'INSERT INTO candidates_passive (lat, lng, heading, n_devices, n_days, ratio, radius_m,'
                    . ' limit_guess, camera_id, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)',
                )->execute($values);
                $id = (int) $this->pdo->lastInsertId();
            } else {
                $id = (int) $existing['id'];
                $this->pdo->prepare(
                    'UPDATE candidates_passive SET lat = ?, lng = ?, heading = ?, n_devices = ?, n_days = ?, ratio = ?,'
                    . ' radius_m = ?, limit_guess = ?, camera_id = ?, updated_at = ? WHERE id = ?',
                )->execute([...$values, $id]);
            }
            $this->pdo->commit();
        } catch (Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }

        return [$id, $isNew];
    }

    /** @return array{id: int|string, camera_id: int|string|null}|null */
    private function matchCandidate(ClusterStats $stats): ?array
    {
        $box = 0.001; // ≈ 110 m: enough for a 35 m match
        $find = $this->pdo->prepare(
            'SELECT id, lat, lng, heading, camera_id FROM candidates_passive'
            . ' WHERE lat BETWEEN ? AND ? AND lng BETWEEN ? AND ?',
        );
        $find->execute([$stats->lat - $box, $stats->lat + $box, $stats->lng - $box, $stats->lng + $box]);
        /**
         * @var array{id: int|string, lat: string, lng: string, heading: int|string,
         *     camera_id: int|string|null} $row
         */
        foreach ($find->fetchAll() as $row) {
            $close = Geo::distanceM($stats->lat, $stats->lng, (float) $row['lat'], (float) $row['lng'])
                <= self::MATCH_RADIUS_M;
            if ($close && Geo::angleDiff($stats->heading, (int) $row['heading']) <= self::MATCH_HEADING_DEG) {
                return ['id' => $row['id'], 'camera_id' => $row['camera_id']];
            }
        }

        return null;
    }

    private function cameraAlive(int $id): bool
    {
        $find = $this->pdo->prepare(
            "SELECT 1 FROM cameras WHERE id = ? AND status IN ('CANDIDATE', 'ACTIVE', 'STALE')",
        );
        $find->execute([$id]);

        return $find->fetchColumn() !== false;
    }

    private function createCamera(ClusterStats $stats, string $type, DateTimeImmutable $now): int
    {
        $time = $now->format('Y-m-d H:i:s');
        $confidence = round(CandidateRules::confidence($stats), 3);
        $this->pdo->prepare(
            'INSERT INTO cameras (type, lat, lng, cell, heading, country, limit_guess, confidence, status, flags,'
            . " version, last_positive_at, created_at, updated_at)"
            . " VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'CANDIDATE', ?, ?, ?, ?, ?)",
        )->execute([
            $type, $stats->lat, $stats->lng, Geo::cell($stats->lat, $stats->lng), $stats->heading,
            (new CountryLocator($this->pdo))->locate($stats->lat, $stats->lng),
            $stats->limitGuess, $confidence, self::FLAG_PASSIVE, Versions::next($this->pdo), $time, $time, $time,
        ]);
        $id = (int) $this->pdo->lastInsertId();
        $this->pdo->prepare(
            'INSERT INTO confidence_log (camera_id, delta, reason, ref_id, created_at)'
            . " VALUES (?, ?, 'cluster', NULL, ?)",
        )->execute([$id, $confidence, $time]);

        return $id;
    }

    /** +0.03 once a day while below 0.45 (02 §6.2). */
    private function boost(int $cameraId, DateTimeImmutable $now): void
    {
        $find = $this->pdo->prepare(
            "SELECT confidence, (SELECT COUNT(*) FROM confidence_log WHERE camera_id = c.id AND reason = 'cluster'"
            . ' AND created_at >= ?) AS today FROM cameras c WHERE c.id = ? AND c.flags & 4 = 0',
        );
        $find->execute([$now->format('Y-m-d 00:00:00'), $cameraId]);
        /** @var array{confidence: string, today: int|string}|false $row */
        $row = $find->fetch();
        if ($row === false || (int) $row['today'] > 0) {
            return;
        }
        $delta = min(self::DAILY_BOOST, CandidateRules::MAX_CONFIDENCE - (float) $row['confidence']);
        if ($delta > 0.0005) {
            (new Confidence($this->pdo))->apply($cameraId, $delta, 'cluster', null, $now);
        }
    }

    /**
     * Clusters that no longer qualify leave the layer; their cameras stay with the votes they have.
     *
     * @param list<int> $kept
     */
    private function dropOthers(array $kept): void
    {
        if ($kept === []) {
            $this->pdo->exec('DELETE FROM candidates_passive');

            return;
        }
        $this->pdo->prepare(
            'DELETE FROM candidates_passive WHERE id NOT IN (' . implode(',', array_fill(0, count($kept), '?')) . ')',
        )->execute($kept);
    }

    /** @return array<string, mixed> */
    private static function feature(int $id, ClusterStats $stats, string $type, float $ratio): array
    {
        return [
            'type' => 'Feature',
            'geometry' => ['type' => 'Point', 'coordinates' => [$stats->lng, $stats->lat]],
            'properties' => [
                'id' => $id, 'camera_type' => $type, 'heading' => $stats->heading, 'devices' => $stats->devices,
                'days' => $stats->days, 'events' => $stats->events, 'ratio' => round($ratio, 3),
                'radius_m' => (int) round($stats->radius80M), 'limit_guess' => $stats->limitGuess,
            ],
        ];
    }

    /** @param list<array<string, mixed>> $features */
    private function writeGeoJson(array $features, DateTimeImmutable $now): void
    {
        $dir = dirname($this->geojsonPath);
        if (!is_dir($dir) && !mkdir($dir, 0750, true) && !is_dir($dir)) {
            throw new RuntimeException("Cannot create {$dir}");
        }
        $json = json_encode(
            ['type' => 'FeatureCollection', 'generated_at' => $now->format(DATE_ATOM), 'features' => $features],
            JSON_THROW_ON_ERROR | JSON_UNESCAPED_SLASHES,
        );
        $tmp = $this->geojsonPath . '.tmp';
        if (file_put_contents($tmp, $json) === false || !rename($tmp, $this->geojsonPath)) {
            throw new RuntimeException("Cannot write {$this->geojsonPath}");
        }
    }
}

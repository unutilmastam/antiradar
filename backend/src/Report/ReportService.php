<?php

declare(strict_types=1);

namespace Ogoh\Report;

use DateInterval;
use DateTimeImmutable;
use Ogoh\Camera\Versions;
use Ogoh\Geo\Geo;
use Ogoh\Region\CountryLocator;
use Ogoh\Signal\Confidence;
use PDO;
use Throwable;

/**
 * Applies a driver's report (docs/02-data-pipeline.md §4): live events for mobile radars and
 * police posts, confidence for known objects, a new CANDIDATE otherwise. Idempotent by client_id.
 */
final class ReportService
{
    public const LIVE_TTL_S = 3 * 3600;
    public const LIVE_EXTEND_S = 2 * 3600;
    public const LIVE_MAX_S = 8 * 3600;
    private const ONE_SIGNAL_S = 86400;

    private readonly Confidence $confidence;
    private readonly Nearby $nearby;

    public function __construct(private readonly PDO $pdo)
    {
        $this->confidence = new Confidence($pdo);
        $this->nearby = new Nearby($pdo);
    }

    /** @return array{status: string, object_id: int|null} */
    public function submit(string $deviceId, ReportRequest $report, DateTimeImmutable $now): array
    {
        $this->pdo->beginTransaction();
        try {
            $previous = $this->pdo->prepare('SELECT outcome, target_id FROM reports WHERE client_id = ?');
            $previous->execute([$report->clientId]);
            $row = $previous->fetch();
            if (is_array($row)) {
                $this->pdo->commit();

                return ['status' => (string) $row['outcome'], 'object_id' => self::id($row['target_id'])];
            }
            $trust = $this->confidence->trust($deviceId);
            [$outcome, $kind, $target] = $this->apply($deviceId, $report, $trust, $now);
            $this->pdo->prepare(
                'INSERT INTO reports (client_id, device_id, type, lat, lng, heading, speed_kmh, accuracy, source,'
                . ' target_kind, target_id, outcome, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)',
            )->execute([
                $report->clientId, $deviceId, $report->type, $report->lat, $report->lng, $report->heading,
                $report->speedKmh, $report->accuracy, $report->source, $kind, $target, $outcome,
                $now->format('Y-m-d H:i:s'),
            ]);
            $this->pdo->commit();
        } catch (Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }

        return ['status' => $outcome, 'object_id' => $target];
    }

    /** @return array{0: string, 1: string|null, 2: int|null} outcome, target kind, target id */
    private function apply(string $deviceId, ReportRequest $report, float $trust, DateTimeImmutable $now): array
    {
        if ($report->type === 'POLICE_POST') {
            $post = $this->nearby->camera($report->lat, $report->lng, $report->heading, 'POLICE_POST');
            if ($post !== null) {
                return $this->mergeCamera($deviceId, (int) $post['id'], $trust, $now);
            }
        }
        if ($report->isLive()) {
            return $this->live($deviceId, $report, $trust, $now);
        }
        $camera = $this->nearby->camera($report->lat, $report->lng, $report->heading);
        if ($camera !== null) {
            return $this->mergeCamera($deviceId, (int) $camera['id'], $trust, $now);
        }

        return ['created', 'camera', $this->createCandidate($report, $trust, $now)];
    }

    /** @return array{0: string, 1: string, 2: int} */
    private function mergeCamera(string $deviceId, int $cameraId, float $trust, DateTimeImmutable $now): array
    {
        // One signal per device and object in 24 h (02 §4.2 #4).
        if (!$this->signalledRecently($deviceId, 'camera', $cameraId, $now)) {
            $this->confidence->apply($cameraId, Confidence::REPORT_WEIGHT * $trust, 'report', null, $now);
        }

        return ['merged', 'camera', $cameraId];
    }

    /** @return array{0: string, 1: string|null, 2: int|null} */
    private function live(string $deviceId, ReportRequest $report, float $trust, DateTimeImmutable $now): array
    {
        $event = $this->nearby->live($report->type, $report->lat, $report->lng, $report->heading, $now);
        if ($event !== null) {
            $id = (int) $event['id'];
            if (!$this->signalledRecently($deviceId, 'live', $id, $now)) {
                self::confirmLive($this->pdo, $event, $now);
            }

            return ['merged', 'live', $id];
        }
        if ($trust < Confidence::LIVE_MIN_TRUST) {
            return ['ignored', null, null];
        }
        $this->pdo->prepare(
            'INSERT INTO live_events (type, lat, lng, cell, heading, source, created_by, created_at, expires_at)'
            . ' VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)',
        )->execute([
            $report->type, $report->lat, $report->lng, Geo::cell($report->lat, $report->lng), $report->heading,
            $report->source, $deviceId, $now->format('Y-m-d H:i:s'),
            $now->add(new DateInterval('PT' . self::LIVE_TTL_S . 'S'))->format('Y-m-d H:i:s'),
        ]);

        return ['created', 'live', (int) $this->pdo->lastInsertId()];
    }

    /**
     * "Still here": +1 confirmation and +2 h, at most 8 h after the first report (02 §4.3).
     *
     * @param array<string, mixed> $event
     */
    public static function confirmLive(PDO $pdo, array $event, DateTimeImmutable $now): void
    {
        $created = new DateTimeImmutable((string) $event['created_at'], $now->getTimezone());
        $expires = new DateTimeImmutable((string) $event['expires_at'], $now->getTimezone());
        $base = max($expires->getTimestamp(), $now->getTimestamp());
        $until = min($base + self::LIVE_EXTEND_S, $created->getTimestamp() + self::LIVE_MAX_S);
        $pdo->prepare('UPDATE live_events SET confirmations = confirmations + 1, expires_at = ? WHERE id = ?')
            ->execute([gmdate('Y-m-d H:i:s', $until), (int) $event['id']]);
    }

    private function createCandidate(ReportRequest $report, float $trust, DateTimeImmutable $now): int
    {
        $time = $now->format('Y-m-d H:i:s');
        $this->pdo->prepare(
            'INSERT INTO cameras (type, lat, lng, cell, heading, country, confidence, status, flags, version,'
            . " last_positive_at, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, 'CANDIDATE', 0, ?, ?, ?, ?)",
        )->execute([
            $report->type, $report->lat, $report->lng, Geo::cell($report->lat, $report->lng), $report->heading,
            (new CountryLocator($this->pdo))->locate($report->lat, $report->lng),
            round(Confidence::NEW_CANDIDATE_WEIGHT * $trust, 3), Versions::next($this->pdo), $time, $time, $time,
        ]);

        return (int) $this->pdo->lastInsertId();
    }

    private function signalledRecently(string $deviceId, string $kind, int $target, DateTimeImmutable $now): bool
    {
        $find = $this->pdo->prepare(
            'SELECT 1 FROM reports WHERE device_id = ? AND target_kind = ? AND target_id = ?'
            . ' AND created_at >= ? LIMIT 1',
        );
        $find->execute([$deviceId, $kind, $target, gmdate('Y-m-d H:i:s', $now->getTimestamp() - self::ONE_SIGNAL_S)]);

        return $find->fetchColumn() !== false;
    }

    private static function id(mixed $value): ?int
    {
        return $value === null ? null : (int) $value;
    }
}

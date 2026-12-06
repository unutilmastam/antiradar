<?php

declare(strict_types=1);

namespace Ogoh\Report;

use DateTimeImmutable;
use Ogoh\Geo\Geo;
use PDO;

/** Finds the object a report belongs to (docs/02-data-pipeline.md §4.2). */
final class Nearby
{
    public const CAMERA_RADIUS_M = 40.0;
    public const LIVE_RADIUS_M = 150.0;
    public const HEADING_DEG = 45.0;

    public function __construct(private readonly PDO $pdo)
    {
    }

    /** @return array<string, mixed>|null nearest camera that is not removed or rejected */
    public function camera(float $lat, float $lng, ?int $heading, ?string $type = null): ?array
    {
        $cells = Geo::cellsAround($lat, $lng);
        $sql = "SELECT * FROM cameras WHERE status IN ('CANDIDATE', 'ACTIVE', 'STALE')"
            . ' AND cell IN (' . implode(',', array_fill(0, 9, '?')) . ')';
        $params = $cells;
        if ($type !== null) {
            $sql .= ' AND type = ?';
            $params[] = $type;
        }
        $find = $this->pdo->prepare($sql);
        $find->execute($params);

        /** @var list<array<string, mixed>> $rows */
        $rows = $find->fetchAll();

        return $this->nearest($rows, $lat, $lng, $heading, self::CAMERA_RADIUS_M);
    }

    /** @return array<string, mixed>|null nearest live event of this type that has not expired */
    public function live(string $type, float $lat, float $lng, ?int $heading, DateTimeImmutable $now): ?array
    {
        $find = $this->pdo->prepare(
            'SELECT * FROM live_events WHERE type = ? AND expires_at > ?'
            . ' AND cell IN (' . implode(',', array_fill(0, 9, '?')) . ')',
        );
        $find->execute([$type, $now->format('Y-m-d H:i:s'), ...Geo::cellsAround($lat, $lng)]);

        /** @var list<array<string, mixed>> $rows */
        $rows = $find->fetchAll();

        return $this->nearest($rows, $lat, $lng, $heading, self::LIVE_RADIUS_M);
    }

    /**
     * @param list<array<string, mixed>> $rows
     * @return array<string, mixed>|null
     */
    private function nearest(array $rows, float $lat, float $lng, ?int $heading, float $radius): ?array
    {
        $best = null;
        $bestDistance = $radius;
        foreach ($rows as $row) {
            $distance = Geo::distanceM($lat, $lng, (float) $row['lat'], (float) $row['lng']);
            $rowHeading = $row['heading'] === null ? null : (int) $row['heading'];
            if ($distance <= $bestDistance && Geo::headingsCompatible($heading, $rowHeading, self::HEADING_DEG)) {
                $best = $row;
                $bestDistance = $distance;
            }
        }

        return $best;
    }
}

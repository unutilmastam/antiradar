<?php

declare(strict_types=1);

namespace Ogoh\Camera;

use PDO;

/**
 * Compact array format of snapshot and delta (docs/04-backend-api.md §3.2):
 * [id, type, lat, lng, heading|null, limit|null, conf, status(A|S), flags].
 */
final class CameraWire
{
    public const DISTRIBUTED = ['ACTIVE', 'STALE'];
    public const DELETED = ['REMOVED', 'REJECTED'];
    public const COLUMNS = 'id, type, lat, lng, heading, speed_limit, confidence, status, flags';

    /**
     * @param array<string, mixed> $row
     * @return list<int|float|string|null>
     */
    public static function fromRow(array $row): array
    {
        return [
            (int) $row['id'],
            (string) $row['type'],
            (float) $row['lat'],
            (float) $row['lng'],
            $row['heading'] === null ? null : (int) $row['heading'],
            $row['speed_limit'] === null ? null : (int) $row['speed_limit'],
            round((float) $row['confidence'], 3),
            $row['status'] === 'ACTIVE' ? 'A' : 'S',
            (int) $row['flags'],
        ];
    }

    /**
     * Average-speed sections of one country pack whose both ends are distributed:
     * [id, start_id, end_id, length_m, limit]. A section belongs to the pack of its start camera.
     *
     * @return list<list<int>>
     */
    public static function avgSections(PDO $pdo, string $country): array
    {
        $statement = $pdo->prepare(
            "SELECT s.id, s.start_id, s.end_id, s.length_m, s.speed_limit FROM avg_sections s"
            . " JOIN cameras a ON a.id = s.start_id JOIN cameras b ON b.id = s.end_id"
            . " WHERE a.country = ? AND a.status IN ('ACTIVE', 'STALE') AND b.status IN ('ACTIVE', 'STALE')"
            . ' ORDER BY s.id',
        );
        $statement->execute([$country]);
        $result = [];
        foreach ($statement->fetchAll(PDO::FETCH_NUM) as $row) {
            $result[] = array_map('intval', array_values($row));
        }

        return $result;
    }
}

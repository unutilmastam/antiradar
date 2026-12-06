<?php

declare(strict_types=1);

namespace Ogoh\Camera;

use DateTimeImmutable;
use PDO;

/**
 * Full snapshot of one country pack (docs/04-backend-api.md §3.2), read in one consistent transaction.
 */
final class Snapshot
{
    /**
     * @return array{version: int, generated_at: string, cameras: list<list<int|float|string|null>>,
     *     avg_sections: list<list<int>>}
     */
    public static function build(PDO $pdo, DateTimeImmutable $now, string $country): array
    {
        $pdo->beginTransaction();
        try {
            $version = Versions::current($pdo);
            $statement = $pdo->prepare(
                'SELECT ' . CameraWire::COLUMNS
                . " FROM cameras WHERE country = ? AND status IN ('ACTIVE', 'STALE') ORDER BY id",
            );
            $statement->execute([$country]);
            $cameras = [];
            foreach ($statement->fetchAll() as $row) {
                /** @var array<string, mixed> $row */
                $cameras[] = CameraWire::fromRow($row);
            }
            $sections = CameraWire::avgSections($pdo, $country);
        } finally {
            $pdo->commit();
        }

        return [
            'version' => $version,
            'generated_at' => $now->format('Y-m-d\TH:i:s\Z'),
            'cameras' => $cameras,
            'avg_sections' => $sections,
        ];
    }
}

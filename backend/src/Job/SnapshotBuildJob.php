<?php

declare(strict_types=1);

namespace Ogoh\Job;

use DateTimeImmutable;
use Ogoh\Camera\Snapshot;
use Ogoh\Camera\SnapshotStore;
use Ogoh\Camera\Versions;
use PDO;

/**
 * Rebuilds the gzip snapshot only when the global version moved (docs/04-backend-api.md §4).
 */
final class SnapshotBuildJob
{
    public function __construct(
        private readonly PDO $pdo,
        private readonly SnapshotStore $store,
    ) {
    }

    /** @return int|null new snapshot version, or null when nothing changed */
    public function run(DateTimeImmutable $now): ?int
    {
        $current = $this->store->current();
        if ($current !== null && $current['version'] === Versions::current($this->pdo)) {
            return null;
        }
        $snapshot = Snapshot::build($this->pdo, $now);
        $this->store->write($snapshot);

        return $snapshot['version'];
    }
}

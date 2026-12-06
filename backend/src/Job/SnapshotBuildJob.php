<?php

declare(strict_types=1);

namespace Ogoh\Job;

use DateTimeImmutable;
use Ogoh\Camera\Snapshot;
use Ogoh\Camera\SnapshotStore;
use Ogoh\Camera\Versions;
use Ogoh\Region\Countries;
use PDO;

/**
 * Rebuilds the gzip snapshot of every country pack, and the pack list, only when the global
 * version moved (docs/04-backend-api.md §3.2a, §4).
 */
final class SnapshotBuildJob
{
    /** @param non-empty-list<string> $countries */
    public function __construct(
        private readonly PDO $pdo,
        private readonly SnapshotStore $store,
        private readonly array $countries = ['UZ'],
    ) {
    }

    /** @return int|null new snapshot version, or null when nothing changed */
    public function run(DateTimeImmutable $now): ?int
    {
        $version = Versions::current($this->pdo);
        $regions = $this->store->regions();
        $listed = $regions === null ? [] : array_column($regions['regions'], 'code');
        if ($regions !== null && $regions['version'] === $version && $listed === $this->countries) {
            return null;
        }
        $list = [];
        foreach ($this->countries as $code) {
            $snapshot = Snapshot::build($this->pdo, $now, $code);
            $path = $this->store->country($code)->write($snapshot);
            $list[] = [
                'code' => $code,
                'cameras' => count($snapshot['cameras']),
                'bytes' => (int) filesize($path),
                'bbox' => Countries::bbox($code),
            ];
            $version = min($version, $snapshot['version']);
        }
        $this->store->writeRegions(['version' => $version, 'regions' => $list]);

        return $version;
    }
}

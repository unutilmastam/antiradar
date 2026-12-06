<?php

declare(strict_types=1);

namespace Ogoh\Job;

use Closure;
use Ogoh\Camera\SnapshotStore;
use Ogoh\Clock;
use Ogoh\Config;
use Ogoh\Crash\CrashStore;
use Ogoh\Database;
use Ogoh\Osm\OverpassClient;
use Ogoh\Osm\SignalsImporter;
use Ogoh\Region\Countries;
use Ogoh\Region\OsmArea;
use PDO;

/**
 * Cron jobs from docs/04-backend-api.md §4. Used by bin/cron.php (schedule) and bin/job.php (by hand).
 */
final class JobRegistry
{
    private ?PDO $pdo = null;

    public function __construct(
        private readonly Config $config,
        private readonly Clock $clock = new Clock(),
    ) {
    }

    /**
     * @return array<string, array{schedule: string, run: Closure(): string}>
     */
    public function jobs(): array
    {
        return [
            'osm-import' => ['schedule' => '*/10 2-4 * * *', 'run' => function (): string {
                $client = OverpassClient::fromConfig($this->config->get('OVERPASS_URLS', OverpassClient::DEFAULT_URLS));
                $areas = OsmArea::all($this->countries());

                $only = $this->config->get('OSM_AREA');

                return (new OsmImportJob($this->pdo(), $client, $areas, $only))->run($this->clock->now());
            }],
            'osm-signals' => ['schedule' => '45 3 * * 0', 'run' => function (): string {
                $client = OverpassClient::fromConfig($this->config->get('OVERPASS_URLS', OverpassClient::DEFAULT_URLS));
                $count = (new SignalsImporter($this->pdo()))->import($client->fetch(OverpassClient::SIGNALS_QUERY));

                return "{$count} traffic signals";
            }],
            'cluster' => ['schedule' => '*/10 * * * *', 'run' => function (): string {
                $stats = (new ClusterJob($this->pdo(), $this->passiveGeoJsonPath()))->run($this->clock->now());

                return (string) json_encode($stats);
            }],
            'score' => ['schedule' => '*/5 * * * *', 'run' => function (): string {
                return (new ScoreJob($this->pdo()))->run($this->clock->now()) . ' status changes';
            }],
            'live-expire' => ['schedule' => '* * * * *', 'run' => function (): string {
                return (new LiveExpireJob($this->pdo()))->run($this->clock->now()) . ' expired';
            }],
            'snapshot-build' => ['schedule' => '*/10 * * * *', 'run' => function (): string {
                $job = new SnapshotBuildJob($this->pdo(), $this->snapshotStore(), $this->countries());
                $version = $job->run($this->clock->now());

                return $version === null ? 'unchanged' : "built v{$version}";
            }],
            'cleanup' => ['schedule' => '30 4 * * *', 'run' => function (): string {
                return (new CleanupJob($this->pdo(), $this->crashStore()))->run($this->clock->now());
            }],
        ];
    }

    public function crashStore(): CrashStore
    {
        return new CrashStore($this->config->storageDir() . '/crash');
    }

    /** @return non-empty-list<string> country packs served, the default first (04 §3.2a) */
    public function countries(): array
    {
        return Countries::parse($this->config->get('COUNTRIES', Countries::DEFAULT));
    }

    /** Passive candidates for the admin (04 §4), outside public/. */
    public function passiveGeoJsonPath(): string
    {
        return $this->config->rootDir . '/storage/passive/candidates.geojson';
    }

    public function snapshotStore(): SnapshotStore
    {
        return new SnapshotStore($this->config->get('SNAPSHOT_DIR', $this->config->rootDir . '/storage/snapshots'));
    }

    /** Connected on first use: most minutes no job needs the database. */
    public function pdo(): PDO
    {
        return $this->pdo ??= Database::connect($this->config);
    }

    /** Records last_run_at / last_ok_at in job_state for the admin panel. */
    public function record(string $job, bool $ok): void
    {
        $time = $this->clock->now()->format('Y-m-d H:i:s');
        $this->pdo()->prepare(
            'INSERT INTO job_state (job, last_run_at, last_ok_at) VALUES (?, ?, ?)'
            . ' ON DUPLICATE KEY UPDATE last_run_at = VALUES(last_run_at),'
            . ' last_ok_at = COALESCE(VALUES(last_ok_at), last_ok_at)',
        )->execute([$job, $time, $ok ? $time : null]);
    }
}

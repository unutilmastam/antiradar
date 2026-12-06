<?php

declare(strict_types=1);

namespace Ogoh\Tests\Integration;

use Ogoh\Camera\SnapshotStore;
use Ogoh\Job\OsmImportJob;
use Ogoh\Job\SnapshotBuildJob;
use Ogoh\Osm\OsmCamera;
use Ogoh\Osm\OsmImporter;
use Ogoh\Osm\OverpassClient;
use Ogoh\Region\CountryLocator;
use Ogoh\Region\OsmArea;
use Ogoh\Sql;

/** Phase 7b: country packs (docs/04-backend-api.md §3.2a, 02 §3). */
final class CountryPacksTest extends DatabaseTestCase
{
    use SignedClient;

    public function testEachPackHoldsOnlyItsCountry(): void
    {
        $tashkent = $this->insertCamera('ACTIVE', 0.9, 1, 41.3, 69.2);
        $moscow = $this->insertCamera('ACTIVE', 0.9, 2, 55.75, 37.6, country: 'RU');
        $this->insertCamera('ACTIVE', 0.9, 2, 0.0, 0.0, country: null);
        $this->setVersion(2);
        $store = new SnapshotStore($this->snapshotDir);

        self::assertSame(2, (new SnapshotBuildJob($this->pdo, $store, ['UZ', 'RU']))->run($this->clock->now()));

        $regions = $store->regions();
        self::assertNotNull($regions);
        self::assertSame(['UZ', 'RU'], array_column($regions['regions'], 'code'));
        self::assertSame([1, 1], array_column($regions['regions'], 'cameras'));
        $device = $this->device();
        $uz = $this->json($this->send($device, 'GET', '/v1/cameras/snapshot'));
        $ru = $this->json($this->send($device, 'GET', '/v1/cameras/snapshot?country=RU'));
        self::assertSame([$tashkent], array_column((array) $uz['cameras'], 0));
        self::assertSame([$moscow], array_column((array) $ru['cameras'], 0));
        $delta = $this->json($this->send($device, 'GET', '/v1/cameras/delta?since=0&country=RU'));
        self::assertSame([$moscow], array_column((array) $delta['upserts'], 0));
        $listed = $this->json($this->send($device, 'GET', '/v1/regions'));
        self::assertSame(2, $listed['version']);
        $this->json($this->send($device, 'GET', '/v1/cameras/delta?since=0&country=XX'), 400);
    }

    public function testNewCamerasTakeTheCountryOfTheNearestCamera(): void
    {
        $this->insertCamera('ACTIVE', 0.9, 1, 55.75, 37.6, country: 'RU');
        $this->insertCamera('ACTIVE', 0.9, 1, 41.0, 71.6);
        $locator = new CountryLocator($this->pdo);

        self::assertSame('RU', $locator->locate(55.9, 37.9));
        // In the KG box, but next to a known Uzbek camera (Namangan).
        self::assertSame('UZ', $locator->locate(41.01, 71.66));
        self::assertSame('KZ', $locator->locate(51.17, 71.43), 'no camera near: the box decides');
        self::assertNull($locator->locate(0.0, 0.0));
    }

    public function testAnAreaImportLeavesOtherAreasAlone(): void
    {
        $uzbek = $this->insertCamera('ACTIVE', 0.9, 1, 41.3, 69.2, flags: 2);
        $this->pdo->exec("UPDATE cameras SET osm_id = 1 WHERE id = {$uzbek}");
        $moscow = OsmArea::all(['RU'])[0];
        $import = ['cameras' => [new OsmCamera(2, 'SPEED_FIXED', 55.75, 37.6, null, 60)], 'sections' => []];

        $stats = (new OsmImporter($this->pdo, $moscow))->import($import, $this->clock->now());

        self::assertSame([1, 0], [$stats['created'], $stats['missing']]);
        self::assertSame('0.900', $this->camera($uzbek)['confidence']);
        self::assertSame('RU', Sql::query($this->pdo, 'SELECT country FROM cameras WHERE osm_id = 2')->fetchColumn());
    }

    public function testImportJobTakesTheOldestAreaAndWaitsAfterAFailure(): void
    {
        $areas = OsmArea::all(['UZ', 'KZ']);
        $job = new OsmImportJob($this->pdo, new OverpassClient([]), $areas);
        $forced = new OsmImportJob($this->pdo, new OverpassClient([]), $areas, 'UZ');
        $now = $this->clock->now();
        $picks = [self::areaId($job->next($now))];
        $this->pdo->exec("INSERT INTO osm_imports (area, imported_at) VALUES ('UZ', '2026-12-05 03:00:00')");
        $picks[] = self::areaId($job->next($now));
        $this->pdo->exec("INSERT INTO osm_imports (area, failed_at) VALUES ('KZ', '2026-12-05 11:50:00')");
        // UZ is fresh and KZ failed 10 minutes ago; half an hour later KZ is tried again.
        $picks[] = self::areaId($job->next($now));
        $picks[] = self::areaId($job->next($now->modify('+30 minutes')));
        $picks[] = self::areaId($forced->next($now));

        self::assertSame(['UZ', 'KZ', null, 'KZ', 'UZ'], $picks);
    }

    private static function areaId(?OsmArea $area): ?string
    {
        return $area?->id;
    }
}

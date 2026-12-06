<?php

declare(strict_types=1);

namespace Ogoh\Tests\Integration;

use Ogoh\Sql;
use Ogoh\Camera\Versions;
use Ogoh\Job\ScoreJob;
use Ogoh\Osm\OsmCamera;
use Ogoh\Osm\OsmImporter;
use Ogoh\Osm\OsmParser;
use RuntimeException;

final class OsmImportTest extends DatabaseTestCase
{
    /** @return array{cameras: list<OsmCamera>, sections: list<\Ogoh\Osm\OsmSection>} */
    private function fixture(): array
    {
        $json = json_decode((string) file_get_contents(dirname(__DIR__) . '/fixtures/overpass-uz.json'), true);
        self::assertIsArray($json);

        return OsmParser::parse($json);
    }

    public function testFirstImportCreatesCandidatesAndSections(): void
    {
        $stats = (new OsmImporter($this->pdo))->import($this->fixture(), $this->clock->now());

        self::assertSame(6, $stats['created']);
        self::assertSame(1, $stats['sections']);
        self::assertSame(1, Versions::current($this->pdo));
        $rows = Sql::query($this->pdo, 'SELECT status, confidence, flags, version FROM cameras')->fetchAll() ?: [];
        foreach ($rows as $row) {
            self::assertSame('CANDIDATE', $row['status']);
            self::assertSame('0.700', $row['confidence']);
            self::assertSame(2, (int) $row['flags']);
            self::assertSame(1, (int) $row['version']);
        }
        $section = Sql::query($this->pdo, 'SELECT length_m, speed_limit FROM avg_sections')->fetch();
        self::assertIsArray($section);
        self::assertEqualsWithDelta(4448, (int) $section['length_m'], 5);
    }

    public function testImportedCamerasBecomeActiveOnNextScoreRun(): void
    {
        (new OsmImporter($this->pdo))->import($this->fixture(), $this->clock->now());
        (new ScoreJob($this->pdo))->run($this->clock->now());

        $statuses = Sql::query($this->pdo, 'SELECT DISTINCT status FROM cameras')->fetchAll(\PDO::FETCH_COLUMN) ?: [];
        self::assertSame(['ACTIVE'], $statuses);
    }

    public function testSameDayReimportChangesNothingAndNextDayCredits(): void
    {
        $importer = new OsmImporter($this->pdo);
        $importer->import($this->fixture(), $this->clock->now());
        $again = (new OsmImporter($this->pdo))->import($this->fixture(), $this->clock->now());
        self::assertSame(0, array_sum($again));
        self::assertSame(1, Versions::current($this->pdo), 'unused version is rolled back');

        $tomorrow = $this->clock->now()->modify('+1 day');
        $next = (new OsmImporter($this->pdo))->import($this->fixture(), $tomorrow);
        self::assertSame(6, $next['credited']);
        $confidences = Sql::query($this->pdo, 'SELECT confidence FROM cameras')->fetchAll(\PDO::FETCH_COLUMN) ?: [];
        self::assertSame(['0.720'], array_values(array_unique($confidences)));
    }

    public function testNearbyDriverReportIsMergedNotDuplicated(): void
    {
        // 10 m from OSM node 101, same direction.
        $id = $this->insertCamera('ACTIVE', 0.8, 0, 41.311171, 69.240562);
        (new OsmImporter($this->pdo))->import($this->fixture(), $this->clock->now());

        $row = $this->camera($id);
        self::assertSame(101, (int) $row['osm_id']);
        self::assertSame(2, (int) $row['flags'] & 2);
        self::assertSame('0.820', $row['confidence']);
        self::assertSame('41.311171', $row['lat'], 'driver-reported position is kept');
        self::assertSame(6, (int) Sql::query($this->pdo, 'SELECT COUNT(*) FROM cameras')->fetchColumn());
    }

    public function testMissingFromOsmIsPenalisedOnce(): void
    {
        $fixture = $this->fixture();
        (new OsmImporter($this->pdo))->import($fixture, $this->clock->now());
        $without101 = array_values(
            array_filter($fixture['cameras'], static fn (OsmCamera $c): bool => $c->osmId !== 101),
        );
        $partial = ['cameras' => $without101, 'sections' => $fixture['sections']];
        $tomorrow = $this->clock->now()->modify('+1 day');

        $stats = (new OsmImporter($this->pdo))->import($partial, $tomorrow);
        self::assertSame(1, $stats['missing']);
        $row = Sql::query($this->pdo, 'SELECT confidence, flags FROM cameras WHERE osm_id = 101')->fetch();
        self::assertIsArray($row);
        self::assertSame('0.600', $row['confidence']);
        self::assertSame(0, (int) $row['flags'] & 2);

        $later = (new OsmImporter($this->pdo))->import($partial, $tomorrow);
        self::assertSame(0, $later['missing']);
    }

    public function testEmptyDownloadDoesNotWipeKnownCameras(): void
    {
        (new OsmImporter($this->pdo))->import($this->fixture(), $this->clock->now());
        $this->expectException(RuntimeException::class);
        $empty = ['cameras' => [], 'sections' => []];
        (new OsmImporter($this->pdo))->import($empty, $this->clock->now()->modify('+1 day'));
    }

    public function testLockedObjectIsNotChangedByImport(): void
    {
        $fixture = $this->fixture();
        (new OsmImporter($this->pdo))->import($fixture, $this->clock->now());
        $this->pdo->exec('UPDATE cameras SET heading = 123, confidence = 0.800, flags = flags | 4 WHERE osm_id = 101');
        $without101 = array_values(
            array_filter($fixture['cameras'], static fn (OsmCamera $c): bool => $c->osmId !== 101),
        );
        $tomorrow = $this->clock->now()->modify('+1 day');

        $missing = (new OsmImporter($this->pdo))->import(
            ['cameras' => $without101, 'sections' => $fixture['sections']],
            $tomorrow,
        );
        (new OsmImporter($this->pdo))->import($fixture, $tomorrow->modify('+1 day'));

        $row = Sql::query($this->pdo, 'SELECT heading, confidence, flags FROM cameras WHERE osm_id = 101')->fetch();
        self::assertIsArray($row);
        self::assertSame([0, 123, '0.800', 6], [
            $missing['missing'],
            (int) $row['heading'],
            $row['confidence'],
            (int) $row['flags'] & 6,
        ]);
    }
}

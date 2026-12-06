<?php

declare(strict_types=1);

namespace Ogoh\Tests\Integration;

use Ogoh\Action\DeltaAction;
use Ogoh\Camera\SnapshotStore;
use Ogoh\Camera\Versions;
use Ogoh\Job\ScoreJob;
use Ogoh\Job\SnapshotBuildJob;
use Ogoh\Region\Packs;
use Slim\Psr7\Factory\ResponseFactory;
use Slim\Psr7\Factory\ServerRequestFactory;

final class ScoreAndSyncTest extends DatabaseTestCase
{
    public function testStatusTransitions(): void
    {
        $promote = $this->insertCamera('CANDIDATE', 0.70, 0);
        $keep = $this->insertCamera('CANDIDATE', 0.69, 0);
        $reject = $this->insertCamera('CANDIDATE', 0.10, 0);
        $stale = $this->insertCamera('ACTIVE', 0.30, 0);
        $removed = $this->insertCamera('ACTIVE', 0.10, 0);
        $revive = $this->insertCamera('STALE', 0.75, 0);
        $locked = $this->insertCamera('ACTIVE', 0.10, 0, flags: 4);

        self::assertSame(6, (new ScoreJob($this->pdo))->run($this->clock->now()));

        self::assertSame('ACTIVE', $this->camera($promote)['status']);
        self::assertSame('CANDIDATE', $this->camera($keep)['status']);
        self::assertSame('REJECTED', $this->camera($reject)['status']);
        self::assertSame('STALE', $this->camera($stale)['status']);
        self::assertSame('REMOVED', $this->camera($removed)['status']);
        self::assertSame('ACTIVE', $this->camera($revive)['status']);
        self::assertSame('ACTIVE', $this->camera($locked)['status']);
        self::assertSame(1, (int) $this->camera($promote)['version']);
        self::assertSame(0, (int) $this->camera($keep)['version']);
        self::assertSame(0, (new ScoreJob($this->pdo))->run($this->clock->now()));
        self::assertSame(1, Versions::current($this->pdo));
    }

    public function testDeltaSendsUpsertsAndDeletesAfterVersion(): void
    {
        $old = $this->insertCamera('ACTIVE', 0.9, 3);
        $changed = $this->insertCamera('STALE', 0.4, 7);
        $deleted = $this->insertCamera('REMOVED', 0.1, 8);
        $this->insertCamera('CANDIDATE', 0.6, 9);
        $this->setVersion(9);

        $delta = $this->delta(5);
        self::assertSame(9, $delta['version']);
        self::assertFalse($delta['full_required']);
        self::assertSame([$changed], array_column($delta['upserts'], 0));
        self::assertSame('S', $delta['upserts'][0][7]);
        self::assertSame([$deleted], $delta['deletes']);
        self::assertNotContains($old, array_column($delta['upserts'], 0));

        self::assertSame([], $this->delta(9)['upserts']);
    }

    public function testDeltaAsksForFullSnapshotWhenTooOldOrAhead(): void
    {
        $this->setVersion(2500);
        self::assertTrue($this->delta(400)['full_required']);
        self::assertFalse($this->delta(500)['full_required']);
        self::assertTrue($this->delta(2600)['full_required']);
    }

    public function testSnapshotBuildOnlyWhenVersionMoved(): void
    {
        $this->insertCamera('ACTIVE', 0.9, 1);
        $this->insertCamera('CANDIDATE', 0.6, 1);
        $this->setVersion(1);
        $store = new SnapshotStore($this->snapshotDir);
        $job = new SnapshotBuildJob($this->pdo, $store);

        self::assertSame(1, $job->run($this->clock->now()));
        self::assertNull($job->run($this->clock->now()));
        $current = $store->country('UZ')->current();
        self::assertNotNull($current);
        $data = json_decode((string) gzdecode((string) file_get_contents($current['path'])), true);
        self::assertIsArray($data);
        self::assertCount(1, $data['cameras'], 'candidates are not distributed');

        $this->setVersion(2);
        self::assertSame(2, $job->run($this->clock->now()));
        self::assertSame(2, $store->country('UZ')->current()['version'] ?? null);
    }

    /**
     * @return array{version: int, upserts: list<list<mixed>>, deletes: list<int>, full_required: bool}
     */
    private function delta(int $since): array
    {
        $request = (new ServerRequestFactory())->createServerRequest('GET', '/v1/cameras/delta?since=' . $since)
            ->withQueryParams(['since' => (string) $since]);
        $action = new DeltaAction($this->pdo, new Packs($this->config));
        $response = $action($request, (new ResponseFactory())->createResponse());
        /** @var array{version: int, upserts: list<list<mixed>>, deletes: list<int>, full_required: bool} $data */
        $data = json_decode((string) $response->getBody(), true, 512, JSON_THROW_ON_ERROR);

        return $data;
    }
}

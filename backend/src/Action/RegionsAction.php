<?php

declare(strict_types=1);

namespace Ogoh\Action;

use Ogoh\Camera\SnapshotStore;
use Ogoh\Clock;
use Ogoh\Job\SnapshotBuildJob;
use Ogoh\Region\Packs;
use PDO;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use RuntimeException;

/** GET /v1/regions (docs/04-backend-api.md §3.2a): the packs with their size, from regions.json. */
final class RegionsAction
{
    public function __construct(
        private readonly PDO $pdo,
        private readonly SnapshotStore $store,
        private readonly Clock $clock,
        private readonly Packs $packs,
    ) {
    }

    public function __invoke(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        // First request after deploy, before cron built the packs.
        $regions = $this->store->regions();
        if ($regions === null) {
            (new SnapshotBuildJob($this->pdo, $this->store, $this->packs->codes))->run($this->clock->now());
            $regions = $this->store->regions() ?? throw new RuntimeException('regions.json not written');
        }

        return Json::write($response->withHeader('Cache-Control', 'no-cache'), $regions);
    }
}

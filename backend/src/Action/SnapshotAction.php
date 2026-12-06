<?php

declare(strict_types=1);

namespace Ogoh\Action;

use Ogoh\Camera\Snapshot;
use Ogoh\Camera\SnapshotStore;
use Ogoh\Clock;
use Ogoh\Region\Packs;
use PDO;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use RuntimeException;

/**
 * GET /v1/cameras/snapshot?country=UZ (docs/04-backend-api.md §3.2). ETag is the version; the prepared
 * gzip file is sent as is to clients that accept gzip.
 */
final class SnapshotAction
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
        // First request after deploy, before cron built one.
        $country = $this->packs->fromRequest($request);
        $store = $this->store->country($country);
        $current = $store->current();
        if ($current === null) {
            $store->write(Snapshot::build($this->pdo, $this->clock->now(), $country));
            $current = $store->current() ?? throw new RuntimeException('Snapshot not written');
        }

        $etag = '"' . $country . '-v' . $current['version'] . '"';
        $response = $response
            ->withHeader('ETag', $etag)
            ->withHeader('Cache-Control', 'no-cache')
            ->withHeader('Vary', 'Accept-Encoding');
        if (in_array($etag, array_map('trim', explode(',', $request->getHeaderLine('If-None-Match'))), true)) {
            return $response->withStatus(304);
        }

        $gz = file_get_contents($current['path']);
        if ($gz === false) {
            throw new RuntimeException('Cannot read snapshot');
        }
        $acceptsGzip = str_contains(strtolower($request->getHeaderLine('Accept-Encoding')), 'gzip');
        if ($acceptsGzip) {
            $response->getBody()->write($gz);
            $response = $response->withHeader('Content-Encoding', 'gzip');
        } else {
            $response->getBody()->write((string) gzdecode($gz));
        }

        return $response->withHeader('Content-Type', 'application/json; charset=utf-8');
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Action;

use Ogoh\Camera\CameraWire;
use Ogoh\Camera\Versions;
use Ogoh\Http\ApiException;
use Ogoh\Region\Packs;
use PDO;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

/**
 * GET /v1/cameras/delta?since=N&country=UZ (docs/04-backend-api.md §3.3), read from cameras.version.
 */
final class DeltaAction
{
    public const MAX_VERSIONS = 2000;

    public function __construct(private readonly PDO $pdo, private readonly Packs $packs)
    {
    }

    public function __invoke(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $since = $request->getQueryParams()['since'] ?? null;
        if (!is_string($since) || !ctype_digit($since) || strlen($since) > 10) {
            throw ApiException::badRequest($request, 'since must be a non-negative integer');
        }
        $since = (int) $since;
        $country = $this->packs->fromRequest($request);

        $this->pdo->beginTransaction();
        try {
            // Version first: rows committed later are at most sent twice, never missed.
            $version = Versions::current($this->pdo);
            if ($since > $version || $version - $since > self::MAX_VERSIONS) {
                return Json::write($response, [
                    'version' => $version,
                    'upserts' => [],
                    'deletes' => [],
                    'full_required' => true,
                    'avg_sections' => [],
                ]);
            }
            [$upserts, $deletes] = $since === $version ? [[], []] : $this->changes($since, $country);
            $sections = CameraWire::avgSections($this->pdo, $country);
        } finally {
            $this->pdo->commit();
        }

        return Json::write($response, [
            'version' => $version,
            'upserts' => $upserts,
            'deletes' => $deletes,
            'full_required' => false,
            'avg_sections' => $sections,
        ]);
    }

    /**
     * @return array{0: list<list<int|float|string|null>>, 1: list<int>}
     */
    private function changes(int $since, string $country): array
    {
        $statement = $this->pdo->prepare(
            'SELECT ' . CameraWire::COLUMNS . " FROM cameras"
            . " WHERE country = ? AND status IN ('ACTIVE', 'STALE', 'REMOVED', 'REJECTED') AND version > ? ORDER BY id",
        );
        $statement->execute([$country, $since]);
        $upserts = [];
        $deletes = [];
        foreach ($statement->fetchAll() as $row) {
            /** @var array<string, mixed> $row */
            if (in_array($row['status'], CameraWire::DELETED, true)) {
                $deletes[] = (int) $row['id'];
            } else {
                $upserts[] = CameraWire::fromRow($row);
            }
        }

        return [$upserts, $deletes];
    }
}

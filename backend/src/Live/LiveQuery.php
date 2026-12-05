<?php

declare(strict_types=1);

namespace Ogoh\Live;

use DateTimeImmutable;
use Ogoh\Geo\Geo;
use PDO;

/**
 * GET /v1/live content (docs/04-backend-api.md §3.4): live events, CANDIDATE objects to ask
 * about and a random sample of ACTIVE objects to re-check (02 §7).
 */
final class LiveQuery
{
    public const MAX_RADIUS_KM = 50.0;
    /** Each ACTIVE object is offered to about one device in this many per day. */
    public const VERIFY_ONE_IN = 20;
    private const METERS_PER_DEGREE = 111_320.0;

    public function __construct(private readonly PDO $pdo)
    {
    }

    /**
     * @return array{events: list<list<int|float|string|null>>, candidates: list<list<int|float|string|null>>,
     *     verify_ids: list<int>}
     */
    public function around(string $deviceId, float $lat, float $lng, float $radiusKm, DateTimeImmutable $now): array
    {
        $radiusM = min($radiusKm, self::MAX_RADIUS_KM) * 1000;
        $box = $this->box($lat, $lng, $radiusM);

        $events = [];
        $live = $this->pdo->prepare(
            'SELECT id, type, lat, lng, heading, confirmations, expires_at FROM live_events'
            . ' WHERE expires_at > ? AND lat BETWEEN ? AND ? AND lng BETWEEN ? AND ? ORDER BY id',
        );
        $live->execute([$now->format('Y-m-d H:i:s'), ...$box]);
        foreach ($live->fetchAll() as $row) {
            /** @var array<string, mixed> $row */
            if (Geo::distanceM($lat, $lng, (float) $row['lat'], (float) $row['lng']) <= $radiusM) {
                $events[] = [
                    (int) $row['id'], (string) $row['type'], (float) $row['lat'], (float) $row['lng'],
                    $row['heading'] === null ? null : (int) $row['heading'], (int) $row['confirmations'],
                    (new DateTimeImmutable((string) $row['expires_at'], $now->getTimezone()))->getTimestamp(),
                ];
            }
        }

        $candidates = [];
        $verify = [];
        $cameras = $this->pdo->prepare(
            "SELECT id, type, lat, lng, heading, status FROM cameras WHERE status IN ('CANDIDATE', 'ACTIVE')"
            . ' AND lat BETWEEN ? AND ? AND lng BETWEEN ? AND ? ORDER BY id',
        );
        $cameras->execute($box);
        $day = $now->format('Y-m-d');
        foreach ($cameras->fetchAll() as $row) {
            /** @var array<string, mixed> $row */
            if (Geo::distanceM($lat, $lng, (float) $row['lat'], (float) $row['lng']) > $radiusM) {
                continue;
            }
            $id = (int) $row['id'];
            if ($row['status'] === 'CANDIDATE') {
                $candidates[] = [
                    $id, (string) $row['type'], (float) $row['lat'], (float) $row['lng'],
                    $row['heading'] === null ? null : (int) $row['heading'],
                ];
            } elseif (self::sampled($deviceId, $id, $day)) {
                $verify[] = $id;
            }
        }

        return ['events' => $events, 'candidates' => $candidates, 'verify_ids' => $verify];
    }

    /** Stable for a device, object and day, so repeated polls ask about the same objects. */
    public static function sampled(string $deviceId, int $objectId, string $day): bool
    {
        return crc32($deviceId . ':' . $objectId . ':' . $day) % self::VERIFY_ONE_IN === 0;
    }

    /** @return array{0: float, 1: float, 2: float, 3: float} */
    private function box(float $lat, float $lng, float $radiusM): array
    {
        $dLat = $radiusM / self::METERS_PER_DEGREE;
        $dLng = $radiusM / (self::METERS_PER_DEGREE * max(0.01, cos(deg2rad($lat))));

        return [$lat - $dLat, $lat + $dLat, $lng - $dLng, $lng + $dLng];
    }
}

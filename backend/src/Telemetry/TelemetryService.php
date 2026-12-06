<?php

declare(strict_types=1);

namespace Ogoh\Telemetry;

use DateTimeImmutable;
use DateTimeZone;
use InvalidArgumentException;
use Ogoh\Geo\Geo;
use Ogoh\Geo\Geohash;
use PDO;
use PDOException;

/**
 * POST /v1/telemetry/brake, /passes and /laser-raw (docs/04-backend-api.md §3.7). A bad body is a 400; a
 * single out-of-range record inside a good body is dropped. Batches are idempotent by client_id.
 */
final class TelemetryService
{
    public const MAX_EVENTS = 200;
    public const MAX_CELLS = 5000;
    private const MAX_AGE_S = 8 * 86400;
    private const UUID = '/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/';
    private const KEY = '/^([0-9b-hjkmnp-z]{7}):([0-7])$/';
    private const MAX_PASSES_PER_CELL = 1000;
    public const MAX_LASER_PACKETS = 200;
    private const LASER_IPI_MIN = 4;
    private const LASER_IPI_MAX = 120;

    public function __construct(private readonly PDO $pdo)
    {
    }

    /**
     * @param mixed $body parsed JSON
     * @return array{accepted: int}
     */
    public function brake(string $deviceId, mixed $body, DateTimeImmutable $now): array
    {
        $clientId = self::clientId($body);
        $events = is_array($body) ? ($body['events'] ?? null) : null;
        if (!is_array($events) || !array_is_list($events) || $events === [] || count($events) > self::MAX_EVENTS) {
            throw new InvalidArgumentException('events must be a list of 1..' . self::MAX_EVENTS);
        }
        $rows = array_values(array_filter(array_map(fn (mixed $e): ?array => self::event($e, $now), $events)));

        return $this->once($clientId, $deviceId, 'brake', $now, function () use ($rows, $deviceId, $now): int {
            $insert = $this->pdo->prepare(
                'INSERT INTO brake_events (device_id, lat, lng, cell, heading, v0, vmin, v1, accuracy, hour_ts,'
                . ' created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)',
            );
            foreach ($rows as $r) {
                $insert->execute([
                    $deviceId, $r['lat'], $r['lng'], Geo::cell($r['lat'], $r['lng']), $r['heading'],
                    $r['v0'], $r['vmin'], $r['v1'], $r['acc'], gmdate('Y-m-d H:i:s', $r['hour']),
                    $now->format('Y-m-d H:i:s'),
                ]);
            }

            return count($rows);
        });
    }

    /**
     * @param mixed $body parsed JSON
     * @return array{accepted: int}
     */
    public function passes(string $deviceId, mixed $body, DateTimeImmutable $now): array
    {
        $clientId = self::clientId($body);
        $day = is_array($body) ? ($body['day'] ?? null) : null;
        $cells = is_array($body) ? ($body['cells'] ?? null) : null;
        $date = is_string($day) ? DateTimeImmutable::createFromFormat('!Y-m-d', $day, new DateTimeZone('UTC')) : false;
        if ($date === false || $date->format('Y-m-d') !== $day) {
            throw new InvalidArgumentException('day must be YYYY-MM-DD');
        }
        if (!is_array($cells) || count($cells) > self::MAX_CELLS) {
            throw new InvalidArgumentException('cells must be an object of at most ' . self::MAX_CELLS);
        }
        $age = $now->getTimestamp() - $date->getTimestamp();
        $valid = [];
        if ($age >= -86400 && $age <= self::MAX_AGE_S) {
            foreach ($cells as $key => $count) {
                if (
                    preg_match(self::KEY, (string) $key, $m) === 1
                    && is_int($count) && $count >= 1 && $count <= self::MAX_PASSES_PER_CELL
                ) {
                    $valid[] = [$m[1], (int) $m[2], $count];
                }
            }
        }

        return $this->once($clientId, $deviceId, 'passes', $now, function () use ($valid, $day): int {
            $upsert = $this->pdo->prepare(
                'INSERT INTO pass_counts (geohash7, hbucket, day, passes, devices) VALUES (?, ?, ?, ?, 1)'
                . ' ON DUPLICATE KEY UPDATE passes = passes + VALUES(passes), devices = devices + 1',
            );
            foreach ($valid as [$hash, $bucket, $count]) {
                $upsert->execute([$hash, $bucket, $day, $count]);
            }

            return count($valid);
        });
    }

    /**
     * Learning-mode packets of a lab device (08 §3.5); the caller checks devices.lab.
     *
     * @param mixed $body parsed JSON
     * @return array{accepted: int}
     */
    public function laserRaw(string $deviceId, mixed $body, DateTimeImmutable $now): array
    {
        $clientId = self::clientId($body);
        $packets = is_array($body) ? ($body['packets'] ?? null) : null;
        if (!is_array($packets) || !array_is_list($packets) || $packets === []) {
            throw new InvalidArgumentException('packets must be a list of 1..' . self::MAX_LASER_PACKETS);
        }
        if (count($packets) > self::MAX_LASER_PACKETS) {
            throw new InvalidArgumentException('packets must be a list of 1..' . self::MAX_LASER_PACKETS);
        }
        $rows = array_values(array_filter(array_map(fn (mixed $p): ?array => self::laserPacket($p, $now), $packets)));

        $store = function () use ($rows, $clientId, $deviceId, $now): int {
            $insert = $this->pdo->prepare(
                'INSERT INTO laser_raw (client_id, device_id, sensor, captured_at, pulses, ipi_us, created_at)'
                . ' VALUES (?, ?, ?, ?, ?, ?, ?)',
            );
            foreach ($rows as $r) {
                $insert->execute([
                    $clientId, $deviceId, $r['sensor'], gmdate('Y-m-d H:i:s', $r['t']), count($r['ipi']) + 1,
                    json_encode($r['ipi'], JSON_THROW_ON_ERROR), $now->format('Y-m-d H:i:s'),
                ]);
            }

            return count($rows);
        };

        return $this->once($clientId, $deviceId, 'laser', $now, $store);
    }

    /** @return array{t: int, sensor: int, ipi: list<int>}|null */
    private static function laserPacket(mixed $p, DateTimeImmutable $now): ?array
    {
        if (!is_array($p) || !is_int($p['t'] ?? null) || !in_array($p['sensor'] ?? null, [0, 1], true)) {
            return null;
        }
        $ipi = $p['ipi_us'] ?? null;
        if (!is_array($ipi) || !array_is_list($ipi)) {
            return null;
        }
        $n = count($ipi);
        $valid = $n >= self::LASER_IPI_MIN && $n <= self::LASER_IPI_MAX
            && $p['t'] <= $now->getTimestamp() + 3600 && $p['t'] >= $now->getTimestamp() - self::MAX_AGE_S;
        $values = [];
        foreach ($ipi as $value) {
            if (!is_int($value) || $value < 1 || $value > 65535) {
                return null;
            }
            $values[] = $value;
        }

        return $valid ? ['t' => $p['t'], 'sensor' => (int) $p['sensor'], 'ipi' => $values] : null;
    }

    /**
     * Runs $store once per client_id; a repeat returns the first answer.
     *
     * @param callable(): int $store
     * @return array{accepted: int}
     */
    private function once(
        string $clientId,
        string $deviceId,
        string $kind,
        DateTimeImmutable $now,
        callable $store,
    ): array {
        $this->pdo->beginTransaction();
        try {
            $this->pdo->prepare(
                'INSERT INTO telemetry_batches (client_id, device_id, kind, accepted, created_at)'
                . ' VALUES (?, ?, ?, 0, ?)',
            )->execute([$clientId, $deviceId, $kind, $now->format('Y-m-d H:i:s')]);
        } catch (PDOException $e) {
            $this->pdo->rollBack();
            if ($e->getCode() !== '23000') {
                throw $e;
            }
            $find = $this->pdo->prepare('SELECT accepted FROM telemetry_batches WHERE client_id = ?');
            $find->execute([$clientId]);

            return ['accepted' => (int) $find->fetchColumn()];
        }
        try {
            $accepted = $store();
            $this->pdo->prepare('UPDATE telemetry_batches SET accepted = ? WHERE client_id = ?')
                ->execute([$accepted, $clientId]);
            $this->pdo->commit();
        } catch (\Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }

        return ['accepted' => $accepted];
    }

    private static function clientId(mixed $body): string
    {
        $id = is_array($body) ? ($body['client_id'] ?? null) : null;
        if (!is_string($id) || preg_match(self::UUID, strtolower($id)) !== 1) {
            throw new InvalidArgumentException('client_id must be a UUID');
        }

        return strtolower($id);
    }

    /**
     * The device-side rules of 02 §5.1, checked again: a record outside them is dropped.
     *
     * @return array{lat: float, lng: float, heading: int, v0: int, vmin: int, v1: int, acc: int, hour: int}|null
     */
    private static function event(mixed $e, DateTimeImmutable $now): ?array
    {
        if (!is_array($e)) {
            return null;
        }
        $num = static fn (string $k): bool => is_int($e[$k] ?? null) || is_float($e[$k] ?? null);
        $int = static fn (string $k): bool => is_int($e[$k] ?? null);
        if (!$num('lat') || !$num('lng') || !$int('heading') || !$int('v0') || !$int('vmin') || !$int('v1')) {
            return null;
        }
        if (!$int('acc') || !$int('hour')) {
            return null;
        }
        $lat = (float) $e['lat'];
        $lng = (float) $e['lng'];
        $hour = $e['hour'];
        $ok = abs($lat) <= 90 && abs($lng) <= 180
            && $e['heading'] >= 0 && $e['heading'] < 360
            && $e['v0'] >= 45 && $e['v0'] <= 250
            && $e['vmin'] >= 20 && $e['vmin'] <= $e['v0'] - 10
            && $e['v1'] >= $e['vmin'] && $e['v1'] <= 250
            && $e['acc'] >= 0 && $e['acc'] <= 15
            && $hour % 3600 === 0 && $hour <= $now->getTimestamp() + 3600
            && $hour >= $now->getTimestamp() - self::MAX_AGE_S;

        return $ok ? [
            'lat' => round($lat, 6), 'lng' => round($lng, 6), 'heading' => $e['heading'], 'v0' => $e['v0'],
            'vmin' => $e['vmin'], 'v1' => $e['v1'], 'acc' => $e['acc'], 'hour' => $hour,
        ] : null;
    }
}

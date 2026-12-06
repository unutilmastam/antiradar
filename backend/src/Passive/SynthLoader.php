<?php

declare(strict_types=1);

namespace Ogoh\Passive;

use DateTimeImmutable;
use Ogoh\Geo\Geo;
use PDO;

/** Writes [SynthBrakes] data into the tables the `cluster` job reads (tests, tools/synth-brakes.php). */
final class SynthLoader
{
    private const DEVICE_PREFIX = 'synth-';
    private const SIGNAL_IDS_FROM = 9_000_000;

    public function __construct(private readonly PDO $pdo)
    {
    }

    public function load(DateTimeImmutable $now, int $seed = 7): SynthBrakes
    {
        $synth = SynthBrakes::generate($now, $seed);
        $time = $now->format('Y-m-d H:i:s');
        $event = $this->pdo->prepare(
            'INSERT INTO brake_events (device_id, lat, lng, cell, heading, v0, vmin, v1, accuracy, hour_ts, created_at)'
            . ' VALUES (?, ?, ?, ?, ?, ?, ?, ?, 5, ?, ?)',
        );
        foreach ($synth->events as $e) {
            $event->execute([
                $e['device_id'], $e['lat'], $e['lng'], Geo::cell($e['lat'], $e['lng']), $e['heading'],
                $e['v0'], $e['vmin'], $e['v1'], $e['hour_ts'], $time,
            ]);
        }
        $pass = $this->pdo->prepare(
            'INSERT INTO pass_counts (geohash7, hbucket, day, passes, devices) VALUES (?, ?, ?, ?, 1)'
            . ' ON DUPLICATE KEY UPDATE passes = passes + VALUES(passes), devices = devices + 1',
        );
        foreach ($synth->passes as $p) {
            $pass->execute([$p['geohash7'], $p['hbucket'], $p['day'], $p['passes']]);
        }
        $signal = $this->pdo->prepare(
            'INSERT IGNORE INTO traffic_signals (osm_id, lat, lng, cell) VALUES (?, ?, ?, ?)',
        );
        foreach ($synth->signals as $s) {
            $signal->execute([$s['osm_id'], $s['lat'], $s['lng'], Geo::cell($s['lat'], $s['lng'])]);
        }

        return $synth;
    }

    /** Removes synthetic events and signals. Pass counts cannot be told apart and stay. */
    public function remove(): int
    {
        $events = $this->pdo->prepare('DELETE FROM brake_events WHERE device_id LIKE ?');
        $events->execute([self::DEVICE_PREFIX . '%']);
        $signals = $this->pdo->prepare('DELETE FROM traffic_signals WHERE osm_id > ? AND osm_id < ?');
        $signals->execute([self::SIGNAL_IDS_FROM, self::SIGNAL_IDS_FROM + 1_000_000]);

        return $events->rowCount() + $signals->rowCount();
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Passive;

use DateTimeImmutable;
use Ogoh\Geo\Geohash;

/**
 * Synthetic braking data for the cluster acceptance check (docs/10-roadmap.md, Phase 7): one
 * real camera among look-alikes that must not become candidates — a traffic light, too few
 * devices, a single day, a busy road with scattered braking, a spot most cars pass without
 * braking. Deterministic for a given seed; the road runs east from [START].
 */
final class SynthBrakes
{
    public const START = [39.654, 66.959];
    public const HEADING = 90;

    /**
     * @var list<array{device_id: string, lat: float, lng: float, heading: int, v0: int, vmin: int, v1: int,
     *     hour_ts: string}>
     */
    public array $events = [];
    /** @var array<string, array{geohash7: string, hbucket: int, day: string, passes: int}> */
    public array $passes = [];
    /** @var list<array{osm_id: int, lat: float, lng: float}> */
    public array $signals = [];
    /** @var array{lat: float, lng: float} */
    public array $camera;

    private function __construct(private readonly DateTimeImmutable $now)
    {
        $this->camera = self::along(0);
    }

    public static function generate(DateTimeImmutable $now, int $seed = 7): self
    {
        mt_srand($seed);
        $s = new self($now);
        // The camera: 12 drivers on 6 days slow to ~60 within 15 m; 40 cars passed in all.
        $s->spot(0, devices: 12, days: 6, events: 24, vmin: 60, passes: 40, prefix: 'cam');
        // A traffic light 700 m on: as tight, but 45% braking is normal there (needs 55%).
        $s->spot(700, devices: 10, days: 5, events: 20, vmin: 35, passes: 45, prefix: 'tl');
        $s->signals[] = ['osm_id' => 9_000_001] + self::along(725);
        // Only 4 drivers.
        $s->spot(1400, devices: 4, days: 5, events: 20, vmin: 50, passes: 25, prefix: 'few');
        // 10 drivers, all on one day (e.g. an accident).
        $s->spot(2100, devices: 10, days: 1, events: 15, vmin: 40, passes: 20, prefix: 'day');
        // Tight and many drivers, but 300 cars passed: braking there is occasional.
        $s->spot(2800, devices: 10, days: 5, events: 15, vmin: 50, passes: 300, prefix: 'rare');
        $s->scatter(from: 3500, to: 6500, events: 150);

        return $s;
    }

    private function spot(int $at, int $devices, int $days, int $events, int $vmin, int $passes, string $prefix): void
    {
        $points = [];
        for ($i = 0; $i < $events; $i++) {
            $point = self::along($at + mt_rand(-12, 12), mt_rand(-4, 4));
            $this->event($prefix . ($i % $devices), $point, $i % $days, $vmin + mt_rand(-3, 3));
            $points[] = $point;
        }
        $this->spreadPasses($points, $passes, $days);
    }

    private function scatter(int $from, int $to, int $events): void
    {
        $points = [];
        for ($i = 0; $i < $events; $i++) {
            $point = self::along(mt_rand($from, $to), mt_rand(-5, 5));
            $this->event('road' . mt_rand(0, 40), $point, mt_rand(0, 20), mt_rand(40, 70));
            $points[] = $point;
        }
        $this->spreadPasses($points, 2000, 20);
    }

    /** @param array{lat: float, lng: float} $point */
    private function event(string $device, array $point, int $daysAgo, int $vmin): void
    {
        $hour = $this->now->modify("-{$daysAgo} days")->setTime(8 + mt_rand(0, 10), 0);
        $this->events[] = [
            'device_id' => substr('synth-' . $device, 0, 24),
            'lat' => $point['lat'],
            'lng' => $point['lng'],
            'heading' => self::HEADING + mt_rand(-8, 8),
            'v0' => $vmin + 20,
            'vmin' => $vmin,
            'v1' => $vmin + 15,
            'hour_ts' => $hour->format('Y-m-d H:i:s'),
        ];
    }

    /** @param list<array{lat: float, lng: float}> $points */
    private function spreadPasses(array $points, int $total, int $days): void
    {
        $cells = array_values(array_unique(array_map(
            static fn (array $p): string => Geohash::encode($p['lat'], $p['lng']),
            $points,
        )));
        $bucket = Geohash::headingBucket(self::HEADING);
        $perCellDay = max(1, intdiv($total, count($cells) * $days));
        foreach ($cells as $cell) {
            for ($d = 0; $d < $days; $d++) {
                $day = $this->now->modify("-{$d} days")->format('Y-m-d');
                $key = "{$cell}:{$bucket}:{$day}";
                $this->passes[$key] ??= ['geohash7' => $cell, 'hbucket' => $bucket, 'day' => $day, 'passes' => 0];
                $this->passes[$key]['passes'] += $perCellDay;
            }
        }
    }

    /** @return array{lat: float, lng: float} a point $meters east of START and $north to the side */
    public static function along(float $meters, float $north = 0.0): array
    {
        return [
            'lat' => round(self::START[0] + $north / 110_540.0, 6),
            'lng' => round(self::START[1] + $meters / (111_320.0 * cos(deg2rad(self::START[0]))), 6),
        ];
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Tests;

use DateTimeImmutable;
use DateTimeZone;
use Ogoh\Geo\Geohash;
use Ogoh\Passive\BrakePoint;
use Ogoh\Passive\CandidateRules;
use Ogoh\Passive\Clusterer;
use Ogoh\Passive\ClusterStats;
use Ogoh\Passive\SynthBrakes;
use PHPUnit\Framework\TestCase;

/** Phase 7 pure parts: geohash, clustering, candidate rules (docs/02-data-pipeline.md §5). */
final class PassiveTest extends TestCase
{
    public function testGeohashAndHeadingBuckets(): void
    {
        self::assertSame('u4pruyd', Geohash::encode(57.64911, 10.40744));
        self::assertSame(0, Geohash::headingBucket(350));
        self::assertSame(0, Geohash::headingBucket(22));
        self::assertSame(1, Geohash::headingBucket(23));
        self::assertSame(2, Geohash::headingBucket(90));
        self::assertSame(7, Geohash::headingBucket(-30));
    }

    public function testOppositeDirectionsAndFarPointsDoNotJoin(): void
    {
        $east = [];
        $west = [];
        for ($i = 0; $i < 5; $i++) {
            $p = SynthBrakes::along($i * 5);
            $east[] = new BrakePoint($p['lat'], $p['lng'], 90, "d{$i}", '2026-12-01', 60);
            $west[] = new BrakePoint($p['lat'], $p['lng'], 270, "w{$i}", '2026-12-01', 60);
        }
        $far = SynthBrakes::along(500);
        $lone = new BrakePoint($far['lat'], $far['lng'], 90, 'x', '2026-12-01', 60);

        $clusters = Clusterer::cluster([...$east, ...$west, $lone]);

        self::assertCount(2, $clusters);
        self::assertSame([5, 5], array_map('count', $clusters));
    }

    public function testSyntheticDataGivesOnlyTheCamera(): void
    {
        $synth = SynthBrakes::generate(new DateTimeImmutable('2026-12-05 12:00:00', new DateTimeZone('UTC')));
        $points = array_map(
            static fn (array $e): BrakePoint => new BrakePoint(
                $e['lat'],
                $e['lng'],
                $e['heading'],
                $e['device_id'],
                substr($e['hour_ts'], 0, 10),
                $e['vmin'],
            ),
            $synth->events,
        );
        $found = [];
        foreach (Clusterer::cluster($points) as $cluster) {
            $stats = ClusterStats::of($cluster);
            $passes = 0;
            foreach ($synth->passes as $p) {
                $sameBucket = $p['hbucket'] === Geohash::headingBucket($stats->heading);
                $passes += $sameBucket && in_array($p['geohash7'], $stats->cells, true) ? $p['passes'] : 0;
            }
            $nearSignal = $stats->lng > SynthBrakes::along(650)['lng'] && $stats->lng < SynthBrakes::along(750)['lng'];
            $type = CandidateRules::type($stats, CandidateRules::ratio($stats, $passes), $nearSignal);
            if ($type !== null) {
                $found[] = [$type, $stats];
            }
        }

        self::assertCount(1, $found);
        [$type, $stats] = $found[0];
        self::assertSame('SPEED_FIXED', $type);
        self::assertSame(60, $stats->limitGuess);
        self::assertSame(12, $stats->devices);
        self::assertEqualsWithDelta($synth->camera['lat'], $stats->lat, 0.0002);
        self::assertEqualsWithDelta($synth->camera['lng'], $stats->lng, 0.0002);
        self::assertEqualsWithDelta(0.45, CandidateRules::confidence($stats), 0.0001);
    }
}

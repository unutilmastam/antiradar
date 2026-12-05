<?php

declare(strict_types=1);

namespace Ogoh\Tests;

use Ogoh\Geo\Geo;
use PHPUnit\Framework\TestCase;

final class GeoTest extends TestCase
{
    public function testCellMatchesTheClientGrid(): void
    {
        self::assertSame(4131 * 100000 + 6924, Geo::cell(41.311081, 69.240562));
        self::assertContains(Geo::cell(41.311081, 69.240562), Geo::cellsAround(41.311081, 69.240562));
        self::assertCount(9, array_unique(Geo::cellsAround(41.311081, 69.240562)));
    }

    public function testDistanceAndBearing(): void
    {
        // 0.001° of latitude ≈ 111 m due north.
        self::assertEqualsWithDelta(111.2, Geo::distanceM(41.0, 69.0, 41.001, 69.0), 0.5);
        self::assertEqualsWithDelta(0.0, Geo::bearingDeg(41.0, 69.0, 41.001, 69.0), 0.01);
        self::assertEqualsWithDelta(90.0, Geo::bearingDeg(41.0, 69.0, 41.0, 69.001), 0.1);
    }

    public function testHeadingTolerance(): void
    {
        self::assertSame(20.0, Geo::angleDiff(350, 10));
        self::assertTrue(Geo::headingsCompatible(350, 30, 45));
        self::assertFalse(Geo::headingsCompatible(0, 90, 45));
        self::assertTrue(Geo::headingsCompatible(null, 90, 45));
    }
}

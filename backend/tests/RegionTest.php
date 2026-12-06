<?php

declare(strict_types=1);

namespace Ogoh\Tests;

use Ogoh\Region\Countries;
use Ogoh\Region\OsmArea;
use PHPUnit\Framework\TestCase;

final class RegionTest extends TestCase
{
    public function testCountriesSettingKeepsKnownCodesInOrder(): void
    {
        self::assertSame(['RU', 'UZ'], Countries::parse(' ru, UZ ,XX,ru'));
        self::assertSame(['UZ'], Countries::parse(''));
    }

    public function testBoxesPreferTheSmallerCountry(): void
    {
        self::assertSame('UZ', Countries::byBox(41.31, 69.24));
        self::assertSame('TJ', Countries::byBox(38.56, 68.77));
        self::assertSame('RU', Countries::byBox(55.75, 37.62));
        self::assertNull(Countries::byBox(0.0, 0.0));
    }

    public function testRussiaIsSplitIntoBandsThatCoverItOnce(): void
    {
        $areas = OsmArea::all(['UZ', 'RU']);
        $russia = array_values(array_filter($areas, static fn (OsmArea $a): bool => $a->country === 'RU'));

        self::assertSame('UZ', $areas[0]->id);
        self::assertNull($areas[0]->bbox);
        self::assertCount(10, $russia);
        self::assertSame(19.6, $russia[0]->bbox[1] ?? null);
        self::assertSame(180.0, $russia[9]->bbox[3] ?? null);
        for ($i = 1; $i < count($russia); $i++) {
            self::assertSame($russia[$i - 1]->bbox[3] ?? null, $russia[$i]->bbox[1] ?? null);
        }
        self::assertStringContainsString('(area.a)(41.18,37,81.9,38.5)', $russia[3]->query());
        self::assertSame(['RU', 41.18, 81.9, 37.0, 38.5], $russia[3]->scope()[1]);
    }
}

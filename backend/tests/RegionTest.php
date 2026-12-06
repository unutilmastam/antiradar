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

    public function testRussiaIsSplitIntoSubjectGroupsThatCoverEachSubjectOnce(): void
    {
        $areas = OsmArea::all(['UZ', 'RU']);
        $russia = array_values(array_filter($areas, static fn (OsmArea $a): bool => $a->country === 'RU'));
        $subjects = array_merge(...array_map(static fn (OsmArea $a): array => $a->subjects ?? [], $russia));

        self::assertSame('UZ', $areas[0]->id);
        self::assertStringContainsString('area["ISO3166-1"="UZ"][admin_level=2]', $areas[0]->query());
        self::assertSame(['RU-1', 'RU-2'], [$russia[0]->id, $russia[1]->id]);
        self::assertCount(10, $russia);
        self::assertCount(83, $subjects);
        self::assertSame($subjects, array_values(array_unique($subjects)));
        self::assertStringContainsString('area["ISO3166-2"~"^(RU-MOW)$"]->.a;', $russia[0]->query());
    }
}

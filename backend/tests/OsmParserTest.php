<?php

declare(strict_types=1);

namespace Ogoh\Tests;

use Ogoh\Osm\OsmCamera;
use Ogoh\Osm\OsmParser;
use PHPUnit\Framework\TestCase;

final class OsmParserTest extends TestCase
{
    /** @return array<int, OsmCamera> */
    private function cameras(): array
    {
        $json = json_decode((string) file_get_contents(__DIR__ . '/fixtures/overpass-uz.json'), true);
        self::assertIsArray($json);
        $result = [];
        foreach (OsmParser::parse($json)['cameras'] as $camera) {
            $result[$camera->osmId] = $camera;
        }

        return $result;
    }

    public function testSpeedCameraNodes(): void
    {
        $cameras = $this->cameras();
        self::assertSame('SPEED_FIXED', $cameras[101]->type);
        self::assertSame(60, $cameras[101]->speedLimit);
        self::assertSame(90, $cameras[101]->heading);
        self::assertNull($cameras[102]->speedLimit);
        self::assertSame(45, $cameras[102]->heading);
    }

    public function testMaxspeedRelationGivesLimitAndHeadingFromTheFromNode(): void
    {
        $camera = $this->cameras()[202];
        self::assertSame('SPEED_FIXED', $camera->type);
        self::assertSame(70, $camera->speedLimit);
        self::assertSame(90, $camera->heading);
    }

    public function testTrafficSignalsRelation(): void
    {
        $camera = $this->cameras()[402];
        self::assertSame('RED_LIGHT', $camera->type);
        self::assertSame(0, $camera->heading);
    }

    public function testAverageSpeedSection(): void
    {
        $json = json_decode((string) file_get_contents(__DIR__ . '/fixtures/overpass-uz.json'), true);
        self::assertIsArray($json);
        $parsed = OsmParser::parse($json);
        self::assertCount(1, $parsed['sections']);
        self::assertSame(301, $parsed['sections'][0]->startOsmId);
        self::assertSame(302, $parsed['sections'][0]->endOsmId);
        self::assertSame(100, $parsed['sections'][0]->speedLimit);
        $cameras = $this->cameras();
        self::assertSame('AVG_START', $cameras[301]->type);
        self::assertSame('AVG_END', $cameras[302]->type);
        // Relation with a device node missing from the response is skipped; plain nodes are not cameras.
        self::assertCount(6, $cameras);
    }

    public function testValueParsing(): void
    {
        self::assertSame(80, OsmParser::speed('50 mph'));
        self::assertSame(90, OsmParser::speed('90 km/h'));
        self::assertNull(OsmParser::speed('none'));
        self::assertSame(350, OsmParser::direction('-10'));
        self::assertNull(OsmParser::direction('forward'));
    }
}

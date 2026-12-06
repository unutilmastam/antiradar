<?php

declare(strict_types=1);

namespace Ogoh\Region;

/**
 * One OSM import unit (docs/02-data-pipeline.md §3): a whole country, or a group of federal
 * subjects of a country whose whole-country area query is too slow for one 50-second run.
 */
final class OsmArea
{
    /** ISO 3166-2 subject groups of the split countries, densest first. */
    private const GROUPS = [
        'RU' => [
            ['RU-MOW'],
            ['RU-MOS'],
            ['RU-BEL', 'RU-BRY', 'RU-VLA', 'RU-VOR', 'RU-IVA', 'RU-KLU', 'RU-KOS', 'RU-KRS'],
            ['RU-LIP', 'RU-ORL', 'RU-RYA', 'RU-SMO', 'RU-TAM', 'RU-TVE', 'RU-TUL', 'RU-YAR'],
            ['RU-SPE', 'RU-LEN', 'RU-ARK', 'RU-VLG', 'RU-KGD', 'RU-KR', 'RU-KO', 'RU-MUR', 'RU-NEN', 'RU-NGR',
                'RU-PSK'],
            ['RU-KDA', 'RU-ROS', 'RU-VGG', 'RU-AST', 'RU-AD', 'RU-KL', 'RU-STA', 'RU-DA', 'RU-IN', 'RU-KB', 'RU-KC',
                'RU-SE', 'RU-CE'],
            ['RU-TA', 'RU-BA', 'RU-SAM', 'RU-NIZ', 'RU-PER', 'RU-SAR', 'RU-ORE', 'RU-PNZ', 'RU-ULY', 'RU-UD', 'RU-CU',
                'RU-KIR', 'RU-ME', 'RU-MO'],
            ['RU-SVE', 'RU-CHE', 'RU-TYU', 'RU-KHM', 'RU-YAN', 'RU-KGN'],
            ['RU-NVS', 'RU-KYA', 'RU-IRK', 'RU-KEM', 'RU-ALT', 'RU-OMS', 'RU-TOM', 'RU-AL', 'RU-TY', 'RU-KK'],
            ['RU-PRI', 'RU-KHA', 'RU-ZAB', 'RU-BU', 'RU-AMU', 'RU-SA', 'RU-SAK', 'RU-KAM', 'RU-MAG', 'RU-YEV',
                'RU-CHU'],
        ],
    ];

    /**
     * @param list<string>|null $subjects ISO 3166-2 codes; null = the whole country
     */
    public function __construct(
        public readonly string $id,
        public readonly string $country,
        public readonly ?array $subjects = null,
    ) {
    }

    /**
     * Import units of the given countries, in that order.
     *
     * @param list<string> $countries
     * @return list<self>
     */
    public static function all(array $countries): array
    {
        $areas = [];
        foreach ($countries as $country) {
            $groups = self::GROUPS[$country] ?? null;
            if ($groups === null) {
                $areas[] = new self($country, $country);
                continue;
            }
            foreach ($groups as $i => $subjects) {
                $areas[] = new self($country . '-' . ($i + 1), $country, $subjects);
            }
        }

        return $areas;
    }

    /** Enforcement objects of this area (02 §3). */
    public function query(): string
    {
        $area = $this->subjects === null
            ? "area[\"ISO3166-1\"=\"{$this->country}\"][admin_level=2]->.a;"
            : 'area["ISO3166-2"~"^(' . implode('|', $this->subjects) . ')$"]->.a;';

        return <<<OVERPASS
            [out:json][timeout:35];
            {$area}
            (
              node["highway"="speed_camera"](area.a);
              relation["type"="enforcement"]["enforcement"~"^(maxspeed|average_speed|traffic_signals)$"](area.a);
            );
            out body;
            >;
            out body qt;
            OVERPASS;
    }
}

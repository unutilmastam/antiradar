<?php

declare(strict_types=1);

namespace Ogoh\Region;

/**
 * One OSM import unit (docs/02-data-pipeline.md §3): a whole country, or a longitude band of a
 * country too large for one 50-second Overpass request and merge.
 */
final class OsmArea
{
    /** Longitude band edges of the split countries; most Russian cameras are west of the Urals. */
    private const BANDS = [
        'RU' => [19.6, 30.0, 34.0, 37.0, 38.5, 42.0, 48.0, 56.0, 66.0, 100.0, 180.0],
    ];

    /**
     * @param array{0: float, 1: float, 2: float, 3: float}|null $bbox [south, west, north, east]
     */
    public function __construct(
        public readonly string $id,
        public readonly string $country,
        public readonly ?array $bbox = null,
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
            $bands = self::BANDS[$country] ?? null;
            if ($bands === null) {
                $areas[] = new self($country, $country);
                continue;
            }
            [$south, , $north] = Countries::bbox($country);
            for ($i = 1; $i < count($bands); $i++) {
                $areas[] = new self("{$country}-{$i}", $country, [$south, $bands[$i - 1], $north, $bands[$i]]);
            }
        }

        return $areas;
    }

    /** Enforcement objects of this area (02 §3). */
    public function query(): string
    {
        $box = $this->bbox === null ? '' : '(' . implode(',', $this->bbox) . ')';

        return <<<OVERPASS
            [out:json][timeout:35];
            area["ISO3166-1"="{$this->country}"][admin_level=2]->.a;
            (
              node["highway"="speed_camera"](area.a){$box};
              relation["type"="enforcement"]["enforcement"~"^(maxspeed|average_speed|traffic_signals)$"](area.a){$box};
            );
            out body;
            >;
            out body qt;
            OVERPASS;
    }

    /**
     * SQL condition selecting this area's cameras (alias-free), with its parameters.
     *
     * @return array{0: string, 1: list<string|float>}
     */
    public function scope(): array
    {
        if ($this->bbox === null) {
            return ['country = ?', [$this->country]];
        }
        [$south, $west, $north, $east] = $this->bbox;

        // Half-open in longitude, so a camera on a band edge belongs to exactly one band.
        return [
            'country = ? AND lat BETWEEN ? AND ? AND lng >= ? AND lng < ?',
            [$this->country, $south, $north, $west, $east],
        ];
    }
}

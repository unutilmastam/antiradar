<?php

declare(strict_types=1);

namespace Ogoh\Osm;

use Ogoh\Geo\Geo;

/**
 * Overpass JSON → cameras and average-speed sections (docs/02-data-pipeline.md §3).
 */
final class OsmParser
{
    private const CARDINAL = [
        'N' => 0, 'NNE' => 22, 'NE' => 45, 'ENE' => 67, 'E' => 90, 'ESE' => 112, 'SE' => 135, 'SSE' => 157,
        'S' => 180, 'SSW' => 202, 'SW' => 225, 'WSW' => 247, 'W' => 270, 'WNW' => 292, 'NW' => 315, 'NNW' => 337,
    ];
    private const MPH_TO_KMH = 1.609344;

    /** @var array<int, array{lat: float, lng: float, tags: array<string, string>}> */
    private array $nodes = [];

    /** @var array<int, OsmCamera> */
    private array $cameras = [];

    /** @var list<OsmSection> */
    private array $sections = [];

    /**
     * @param array<mixed> $overpass decoded Overpass response
     * @return array{cameras: list<OsmCamera>, sections: list<OsmSection>}
     */
    public static function parse(array $overpass): array
    {
        $parser = new self();
        $elements = is_array($overpass['elements'] ?? null) ? $overpass['elements'] : [];
        foreach ($elements as $element) {
            if (is_array($element) && ($element['type'] ?? null) === 'node') {
                $parser->addNode($element);
            }
        }
        foreach ($parser->nodes as $id => $node) {
            if (($node['tags']['highway'] ?? null) === 'speed_camera') {
                $parser->put($id, 'SPEED_FIXED', null, self::speed($node['tags']['maxspeed'] ?? null));
            }
        }
        foreach ($elements as $element) {
            if (is_array($element) && ($element['type'] ?? null) === 'relation') {
                $parser->addRelation($element);
            }
        }

        return ['cameras' => array_values($parser->cameras), 'sections' => $parser->sections];
    }

    /**
     * @param array<mixed> $element
     */
    private function addNode(array $element): void
    {
        $id = $element['id'] ?? null;
        if (!is_int($id) || !is_numeric($element['lat'] ?? null) || !is_numeric($element['lon'] ?? null)) {
            return;
        }
        $tags = [];
        foreach (is_array($element['tags'] ?? null) ? $element['tags'] : [] as $key => $value) {
            if (is_string($key) && is_string($value)) {
                $tags[$key] = $value;
            }
        }
        $this->nodes[$id] = ['lat' => (float) $element['lat'], 'lng' => (float) $element['lon'], 'tags' => $tags];
    }

    /**
     * @param array<mixed> $relation
     */
    private function addRelation(array $relation): void
    {
        $tags = is_array($relation['tags'] ?? null) ? $relation['tags'] : [];
        if (($tags['type'] ?? null) !== 'enforcement') {
            return;
        }
        $limit = self::speed($tags['maxspeed'] ?? null);
        $roles = ['device' => [], 'from' => [], 'to' => []];
        foreach (is_array($relation['members'] ?? null) ? $relation['members'] : [] as $member) {
            if (
                is_array($member) && ($member['type'] ?? null) === 'node' && is_int($member['ref'] ?? null)
                && isset($roles[$member['role'] ?? '']) && isset($this->nodes[$member['ref']])
            ) {
                $roles[$member['role']][] = $member['ref'];
            }
        }

        switch ($tags['enforcement'] ?? null) {
            case 'maxspeed':
            case 'traffic_signals':
                $type = $tags['enforcement'] === 'maxspeed' ? 'SPEED_FIXED' : 'RED_LIGHT';
                $from = $roles['from'][0] ?? null;
                foreach ($roles['device'] as $device) {
                    // Traffic flows from the "from" node towards the device.
                    $heading = $from === null ? null : $this->bearing($from, $device);
                    $this->put($device, $type, $heading, $limit);
                }
                break;
            case 'average_speed':
                $start = $roles['from'][0] ?? null;
                $end = $roles['to'][0] ?? null;
                if ($start === null || $end === null || $start === $end) {
                    return;
                }
                $this->put($start, 'AVG_START', null, $limit);
                $this->put($end, 'AVG_END', null, $limit);
                $this->sections[] = new OsmSection($start, $end, $limit);
                break;
        }
    }

    /** Adds or refines a camera; relation data overrides the bare node tag type. */
    private function put(int $nodeId, string $type, ?int $derivedHeading, ?int $limit): void
    {
        $node = $this->nodes[$nodeId];
        $existing = $this->cameras[$nodeId] ?? null;
        $heading = self::direction($node['tags']['direction'] ?? $node['tags']['camera:direction'] ?? null)
            ?? $derivedHeading
            ?? $existing?->heading;
        $limit ??= self::speed($node['tags']['maxspeed'] ?? null) ?? $existing?->speedLimit;
        $this->cameras[$nodeId] = new OsmCamera($nodeId, $type, $node['lat'], $node['lng'], $heading, $limit);
    }

    private function bearing(int $fromId, int $toId): int
    {
        $a = $this->nodes[$fromId];
        $b = $this->nodes[$toId];

        return (int) round(Geo::bearingDeg($a['lat'], $a['lng'], $b['lat'], $b['lng'])) % 360;
    }

    /** "70", "70 km/h", "45 mph" → km/h; anything else (e.g. "RU:urban", "signals") → null. */
    public static function speed(mixed $value): ?int
    {
        if (!is_string($value) || preg_match('/^\s*(\d{1,3})\s*(mph|km\/h|kmh)?\s*$/i', $value, $m) !== 1) {
            return null;
        }
        $speed = (int) $m[1];
        if (strtolower($m[2] ?? '') === 'mph') {
            $speed = (int) round($speed * self::MPH_TO_KMH);
        }

        return $speed >= 5 && $speed <= 150 ? $speed : null;
    }

    /** "215", "NE" → degrees; "forward"/"backward" need the way and are treated as unknown. */
    public static function direction(mixed $value): ?int
    {
        if (!is_string($value)) {
            return null;
        }
        $value = strtoupper(trim($value));
        if (is_numeric($value)) {
            $deg = (int) round((float) $value);

            return (($deg % 360) + 360) % 360;
        }

        return self::CARDINAL[$value] ?? null;
    }
}

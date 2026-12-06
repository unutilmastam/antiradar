<?php

declare(strict_types=1);

namespace Ogoh\Osm;

/**
 * Average-speed section between two OSM nodes (enforcement=average_speed, roles from/to).
 */
final class OsmSection
{
    public function __construct(
        public readonly int $startOsmId,
        public readonly int $endOsmId,
        public readonly ?int $speedLimit,
    ) {
    }
}

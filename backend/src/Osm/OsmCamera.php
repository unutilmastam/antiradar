<?php

declare(strict_types=1);

namespace Ogoh\Osm;

final class OsmCamera
{
    public function __construct(
        public readonly int $osmId,
        public readonly string $type,
        public readonly float $lat,
        public readonly float $lng,
        public readonly ?int $heading,
        public readonly ?int $speedLimit,
    ) {
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Passive;

/** One braking event as the clusterer sees it. */
final class BrakePoint
{
    public function __construct(
        public readonly float $lat,
        public readonly float $lng,
        public readonly int $heading,
        public readonly string $deviceId,
        /** Y-m-d of the event hour. */
        public readonly string $day,
        public readonly int $vmin,
    ) {
    }
}

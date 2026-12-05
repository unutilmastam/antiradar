<?php

declare(strict_types=1);

namespace Ogoh;

use DateTimeImmutable;
use DateTimeZone;

/**
 * Current time in UTC. Tests replace it with a fixed instant.
 */
class Clock
{
    public function now(): DateTimeImmutable
    {
        return new DateTimeImmutable('now', new DateTimeZone('UTC'));
    }
}

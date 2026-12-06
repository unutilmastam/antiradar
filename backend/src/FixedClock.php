<?php

declare(strict_types=1);

namespace Ogoh;

use DateTimeImmutable;

final class FixedClock extends Clock
{
    public function __construct(public DateTimeImmutable $time)
    {
    }

    public function now(): DateTimeImmutable
    {
        return $this->time;
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Report;

use InvalidArgumentException;

/** Shared checks for report and vote bodies. */
final class Input
{
    /** @param array<mixed> $body */
    public static function coordinate(array $body, string $key, float $max): float
    {
        $value = $body[$key] ?? null;
        if (!is_int($value) && !is_float($value) || abs((float) $value) > $max) {
            throw new InvalidArgumentException("{$key} out of range");
        }

        return (float) $value;
    }

    /** @param array<mixed> $body */
    public static function optionalInt(array $body, string $key, int $min, int $max): ?int
    {
        $value = $body[$key] ?? null;
        if ($value === null) {
            return null;
        }
        if (is_float($value) && floor($value) === $value) {
            $value = (int) $value;
        }
        if (!is_int($value) || $value < $min || $value > $max) {
            throw new InvalidArgumentException("{$key} must be an integer {$min}..{$max}");
        }

        return $value;
    }
}

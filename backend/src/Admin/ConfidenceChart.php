<?php

declare(strict_types=1);

namespace Ogoh\Admin;

/**
 * Confidence history for the camera page: replays confidence_log backwards from the current value
 * and returns SVG polyline points (x: step, y: 0..1 scaled to the box, 1 at the top).
 */
final class ConfidenceChart
{
    public const WIDTH = 600;
    public const HEIGHT = 120;

    /**
     * @param list<array<string, mixed>> $log newest first, each with a `delta`
     * @return list<float> confidence values, oldest first, ending with $current
     */
    public static function series(float $current, array $log): array
    {
        $values = [$current];
        $value = $current;
        foreach ($log as $entry) {
            $value = max(0.0, min(1.0, $value - (float) ($entry['delta'] ?? 0)));
            $values[] = $value;
        }

        return array_reverse($values);
    }

    /** @param list<float> $series */
    public static function points(array $series): string
    {
        $last = max(1, count($series) - 1);
        $points = [];
        foreach ($series as $i => $value) {
            $points[] = sprintf(
                '%.1f,%.1f',
                $i * self::WIDTH / $last,
                (1 - $value) * self::HEIGHT,
            );
        }

        return implode(' ', $points);
    }
}

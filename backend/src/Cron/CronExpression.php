<?php

declare(strict_types=1);

namespace Ogoh\Cron;

use DateTimeInterface;
use InvalidArgumentException;

/**
 * Minimal 5-field cron matcher: "*", "*\/n", "a", "a-b", "a-b/n" and comma lists.
 */
final class CronExpression
{
    private const RANGES = [[0, 59], [0, 23], [1, 31], [1, 12], [0, 6]];

    /** @var list<array<int, true>> */
    private readonly array $fields;

    public function __construct(string $expression)
    {
        $parts = preg_split('/\s+/', trim($expression)) ?: [];
        if (count($parts) !== 5) {
            throw new InvalidArgumentException("Cron expression must have 5 fields: {$expression}");
        }
        $fields = [];
        foreach ($parts as $i => $part) {
            $fields[] = self::parseField($part, self::RANGES[$i][0], self::RANGES[$i][1]);
        }
        $this->fields = $fields;
    }

    public function matches(DateTimeInterface $time): bool
    {
        $values = [
            (int) $time->format('i'),
            (int) $time->format('G'),
            (int) $time->format('j'),
            (int) $time->format('n'),
            (int) $time->format('w'),
        ];
        foreach ($values as $i => $value) {
            if (!isset($this->fields[$i][$value])) {
                return false;
            }
        }

        return true;
    }

    /**
     * @return array<int, true>
     */
    private static function parseField(string $field, int $min, int $max): array
    {
        $result = [];
        foreach (explode(',', $field) as $item) {
            if (preg_match('/^(\*|\d+(?:-\d+)?)(?:\/(\d+))?$/', $item, $m) !== 1) {
                throw new InvalidArgumentException("Bad cron field: {$field}");
            }
            $step = isset($m[2]) ? (int) $m[2] : 1;
            if ($m[1] === '*') {
                [$from, $to] = [$min, $max];
            } elseif (str_contains($m[1], '-')) {
                [$from, $to] = array_map('intval', explode('-', $m[1]));
            } else {
                $from = (int) $m[1];
                $to = isset($m[2]) ? $max : $from;
            }
            if ($step < 1 || $from < $min || $to > $max || $from > $to) {
                throw new InvalidArgumentException("Cron field out of range: {$field}");
            }
            for ($v = $from; $v <= $to; $v += $step) {
                $result[$v] = true;
            }
        }

        return $result;
    }
}

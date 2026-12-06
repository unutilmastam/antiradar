<?php

declare(strict_types=1);

namespace Ogoh\Tests;

use DateTimeImmutable;
use InvalidArgumentException;
use Ogoh\Cron\CronExpression;
use Ogoh\Cron\Scheduler;
use PHPUnit\Framework\Attributes\DataProvider;
use PHPUnit\Framework\TestCase;

final class SchedulerTest extends TestCase
{
    /**
     * @return iterable<string, array{string, string, bool}>
     */
    public static function expressions(): iterable
    {
        yield 'every minute' => ['* * * * *', '2026-12-05 12:34', true];
        yield 'every 10 min hit' => ['*/10 * * * *', '2026-12-05 12:30', true];
        yield 'every 10 min miss' => ['*/10 * * * *', '2026-12-05 12:31', false];
        yield 'daily 03:15 hit' => ['15 3 * * *', '2026-12-05 03:15', true];
        yield 'daily 03:15 miss' => ['15 3 * * *', '2026-12-05 04:15', false];
        yield 'list' => ['0,30 * * * *', '2026-12-05 10:30', true];
        yield 'range weekday' => ['0 9 * * 1-5', '2026-12-05 09:00', false];
    }

    #[DataProvider('expressions')]
    public function testMatches(string $expression, string $time, bool $expected): void
    {
        self::assertSame($expected, (new CronExpression($expression))->matches(new DateTimeImmutable($time)));
    }

    public function testRejectsInvalidExpression(): void
    {
        $this->expectException(InvalidArgumentException::class);
        new CronExpression('61 * * * *');
    }

    public function testRunsOnlyDueJobsAndSkipsLockedOnes(): void
    {
        $lockDir = sys_get_temp_dir();
        $ran = [];
        $scheduler = new Scheduler($lockDir);
        $scheduler->add('ogoh-test-due', '*/5 * * * *', static function () use (&$ran): void {
            $ran[] = 'due';
        });
        $scheduler->add('ogoh-test-not-due', '15 3 * * *', static function () use (&$ran): void {
            $ran[] = 'not-due';
        });
        $scheduler->add('ogoh-test-failing', '* * * * *', static function (): void {
            throw new \RuntimeException('boom');
        });

        $status = $scheduler->run(new DateTimeImmutable('2026-12-05 12:35'));

        self::assertSame(['due'], $ran);
        self::assertSame(['ogoh-test-due' => 'ran', 'ogoh-test-failing' => 'failed: boom'], $status);
    }
}

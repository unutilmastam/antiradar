<?php

declare(strict_types=1);

namespace Ogoh\Cron;

use DateTimeImmutable;
use Throwable;

/**
 * Called once a minute by the single cPanel cron entry (bin/cron.php).
 * Each job runs only when its schedule matches and only if its lock is free.
 */
final class Scheduler
{
    /** @var list<array{name: string, schedule: CronExpression, job: callable(): void}> */
    private array $jobs = [];

    public function __construct(private readonly string $lockDir)
    {
    }

    /**
     * @param callable(): void $job
     */
    public function add(string $name, string $schedule, callable $job): void
    {
        $this->jobs[] = ['name' => $name, 'schedule' => new CronExpression($schedule), 'job' => $job];
    }

    /**
     * @return array<string, string> job name => "ran" | "locked" | "failed: ..."
     */
    public function run(DateTimeImmutable $now): array
    {
        $result = [];
        foreach ($this->jobs as $entry) {
            if (!$entry['schedule']->matches($now)) {
                continue;
            }
            $result[$entry['name']] = $this->runLocked($entry['name'], $entry['job']);
        }

        return $result;
    }

    /**
     * @param callable(): void $job
     */
    private function runLocked(string $name, callable $job): string
    {
        $handle = fopen($this->lockDir . '/' . $name . '.lock', 'c');
        if ($handle === false) {
            return 'failed: cannot open lock file';
        }
        try {
            if (!flock($handle, LOCK_EX | LOCK_NB)) {
                return 'locked';
            }
            $job();

            return 'ran';
        } catch (Throwable $e) {
            return 'failed: ' . $e->getMessage();
        } finally {
            flock($handle, LOCK_UN);
            fclose($handle);
        }
    }
}

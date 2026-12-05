<?php

declare(strict_types=1);

// Single cPanel cron entry:  * * * * * php /home/USER/ogoh/backend/bin/cron.php
// Jobs: docs/04-backend-api.md §4, registered in Ogoh\Job\JobRegistry.

use Ogoh\Config;
use Ogoh\Cron\Scheduler;
use Ogoh\Job\JobRegistry;

require __DIR__ . '/../vendor/autoload.php';

$root = dirname(__DIR__);
$now = new DateTimeImmutable('now', new DateTimeZone('UTC'));
$registry = new JobRegistry(Config::load($root));

$scheduler = new Scheduler($root . '/storage/locks');
$scheduler->add('heartbeat', '* * * * *', static function () use ($root, $now): void {
    file_put_contents($root . '/storage/logs/cron-heartbeat.txt', $now->format(DATE_ATOM) . "\n");
});
foreach ($registry->jobs() as $name => $job) {
    $scheduler->add($name, $job['schedule'], $job['run']);
}

foreach ($scheduler->run($now) as $job => $status) {
    if ($job !== 'heartbeat') {
        try {
            $registry->record($job, str_starts_with($status, 'ran'));
        } catch (Throwable $e) {
            $status .= ' (job_state not written: ' . $e->getMessage() . ')';
        }
    }
    $line = $now->format(DATE_ATOM) . " {$job}: {$status}\n";
    file_put_contents($root . '/storage/logs/cron.log', $line, FILE_APPEND);
    if (!str_starts_with($status, 'ran')) {
        fwrite(STDERR, $line);
    }
}

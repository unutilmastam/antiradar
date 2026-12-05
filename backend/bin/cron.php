<?php

declare(strict_types=1);

// Single cPanel cron entry:  * * * * * php /home/USER/ogoh/backend/bin/cron.php
// Jobs from docs/04-backend-api.md §4 are registered here as they are implemented.

use Ogoh\Cron\Scheduler;

require __DIR__ . '/../vendor/autoload.php';

$root = dirname(__DIR__);
$now = new DateTimeImmutable('now', new DateTimeZone('UTC'));

$scheduler = new Scheduler($root . '/storage/locks');
$scheduler->add('heartbeat', '* * * * *', static function () use ($root, $now): void {
    file_put_contents($root . '/storage/logs/cron-heartbeat.txt', $now->format(DATE_ATOM) . "\n");
});

foreach ($scheduler->run($now) as $job => $status) {
    if ($status !== 'ran') {
        fwrite(STDERR, "{$job}: {$status}\n");
    }
}

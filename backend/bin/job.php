<?php

declare(strict_types=1);

// Runs one cron job now:  php bin/job.php osm-import | score | snapshot-build
// For the first deploy and for checks from cPanel Terminal (docs/SETUP.md).

use Ogoh\Config;
use Ogoh\Cron\Scheduler;
use Ogoh\Job\JobRegistry;

require __DIR__ . '/../vendor/autoload.php';

$root = dirname(__DIR__);
$registry = new JobRegistry(Config::load($root));
$jobs = $registry->jobs();
$name = $argv[1] ?? '';
if (!isset($jobs[$name])) {
    fwrite(STDERR, 'Usage: php bin/job.php ' . implode('|', array_keys($jobs)) . "\n");
    exit(2);
}

$scheduler = new Scheduler($root . '/storage/locks');
$scheduler->add($name, $jobs[$name]['schedule'], $jobs[$name]['run']);
$status = $scheduler->runNow($name);
$registry->record($name, str_starts_with($status, 'ran'));
echo "{$name}: {$status}\n";
exit(str_starts_with($status, 'ran') ? 0 : 1);

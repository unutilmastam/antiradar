<?php

declare(strict_types=1);

/**
 * Loads synthetic braking data (Ogoh\Passive\SynthBrakes) into the database from .env, for
 * checking the `cluster` job by hand on a test server:
 *
 *   php tools/synth-brakes.php            # insert, then: php bin/job.php cluster
 *   php tools/synth-brakes.php --remove   # delete the synthetic rows again
 *
 * Expected: exactly one passive candidate, at the "camera" point printed below.
 */

use Ogoh\Config;
use Ogoh\Database;
use Ogoh\Passive\SynthLoader;

require dirname(__DIR__) . '/vendor/autoload.php';

$config = Config::load(dirname(__DIR__));
$pdo = Database::connect($config);
$loader = new SynthLoader($pdo);
if (in_array('--remove', $argv, true)) {
    echo 'removed ', $loader->remove(), " rows\n";
    exit(0);
}
$synth = $loader->load(new DateTimeImmutable('now', new DateTimeZone('UTC')));
printf(
    "inserted %d brake events, %d pass cells, %d signals; camera at %.6f,%.6f\n",
    count($synth->events),
    count($synth->passes),
    count($synth->signals),
    $synth->camera['lat'],
    $synth->camera['lng'],
);

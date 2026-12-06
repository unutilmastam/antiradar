<?php

declare(strict_types=1);

use Ogoh\Config;
use Ogoh\Database;
use Ogoh\Migration\Migrator;

require __DIR__ . '/../vendor/autoload.php';

$root = dirname(__DIR__);
$config = Config::load($root);
$migrator = new Migrator(Database::connect($config), $root . '/migrations');
$applied = $migrator->migrate();

echo $applied === []
    ? "Nothing to migrate.\n"
    : 'Applied: ' . implode(', ', $applied) . "\n";

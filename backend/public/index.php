<?php

declare(strict_types=1);

use Ogoh\AppFactory;
use Ogoh\Config;

require __DIR__ . '/../vendor/autoload.php';

$config = Config::load(dirname(__DIR__));
AppFactory::create($config)->run();

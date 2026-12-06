<?php

declare(strict_types=1);

// CI check after a live OSM import: Uzbekistan objects are in the database (Phase 3 acceptance).

require __DIR__ . '/../vendor/autoload.php';

use Ogoh\Config;
use Ogoh\Database;
use Ogoh\Sql;

$pdo = Database::connect(Config::load(dirname(__DIR__)));
$rows = Sql::query(
    $pdo,
    'SELECT type, status, COUNT(*) AS n, MIN(lat) AS min_lat, MAX(lat) AS max_lat, MIN(lng) AS min_lng,'
    . ' MAX(lng) AS max_lng FROM cameras WHERE osm_id IS NOT NULL AND country = \'UZ\' GROUP BY type, status',
)->fetchAll() ?: [];
$total = 0;
foreach ($rows as $row) {
    printf(
        "%-12s %-10s %5d  lat %s..%s  lng %s..%s\n",
        $row['type'],
        $row['status'],
        $row['n'],
        $row['min_lat'],
        $row['max_lat'],
        $row['min_lng'],
        $row['max_lng'],
    );
    $total += (int) $row['n'];
    // Uzbekistan bounding box, with margin.
    $inside = (float) $row['min_lat'] >= 37 && (float) $row['max_lat'] <= 46
        && (float) $row['min_lng'] >= 55 && (float) $row['max_lng'] <= 74;
    if (!$inside) {
        fwrite(STDERR, "Objects outside Uzbekistan\n");
        exit(1);
    }
}
echo "OSM objects: {$total}\n";
exit($total > 0 ? 0 : 1);

<?php

declare(strict_types=1);

namespace Ogoh\Camera;

use PDO;
use RuntimeException;

/**
 * Global change counter meta.global_version (docs/05-database.md "Versiyalash").
 */
final class Versions
{
    public static function current(PDO $pdo): int
    {
        $statement = $pdo->query("SELECT v FROM meta WHERE k = 'global_version'");
        $value = $statement === false ? false : $statement->fetchColumn();
        if ($value === false) {
            throw new RuntimeException('meta.global_version missing: run bin/migrate.php');
        }

        return (int) $value;
    }

    /**
     * Reserves the next version. Must run inside a transaction: the row lock is held until commit,
     * so versions become visible to readers in order. A rollback returns the number unused.
     */
    public static function next(PDO $pdo): int
    {
        if (!$pdo->inTransaction()) {
            throw new RuntimeException('Versions::next() needs an open transaction');
        }
        $statement = $pdo->query("SELECT v FROM meta WHERE k = 'global_version' FOR UPDATE");
        $value = $statement === false ? false : $statement->fetchColumn();
        if ($value === false) {
            throw new RuntimeException('meta.global_version missing: run bin/migrate.php');
        }
        $next = (int) $value + 1;
        $pdo->prepare("UPDATE meta SET v = ? WHERE k = 'global_version'")->execute([(string) $next]);

        return $next;
    }
}

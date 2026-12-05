<?php

declare(strict_types=1);

namespace Ogoh;

use PDO;
use PDOStatement;
use RuntimeException;

final class Sql
{
    /** PDO::query() that never returns false (the connection throws on errors anyway). */
    public static function query(PDO $pdo, string $sql): PDOStatement
    {
        $statement = $pdo->query($sql);
        if ($statement === false) {
            throw new RuntimeException('Query failed: ' . $sql);
        }

        return $statement;
    }
}

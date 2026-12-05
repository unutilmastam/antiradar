<?php

declare(strict_types=1);

namespace Ogoh\Tests;

use Ogoh\Migration\Migrator;
use PDO;
use PHPUnit\Framework\TestCase;
use RuntimeException;

final class MigratorTest extends TestCase
{
    private string $dir;
    private PDO $pdo;

    protected function setUp(): void
    {
        $this->dir = sys_get_temp_dir() . '/ogoh-migrations-' . bin2hex(random_bytes(4));
        mkdir($this->dir);
        $this->pdo = new PDO('sqlite::memory:', null, null, [PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION]);
    }

    protected function tearDown(): void
    {
        foreach (glob($this->dir . '/*') ?: [] as $file) {
            unlink($file);
        }
        rmdir($this->dir);
    }

    public function testAppliesPendingMigrationsInOrderOnce(): void
    {
        file_put_contents($this->dir . '/0002_add_b.sql', "INSERT INTO a (v) VALUES ('second');\n");
        file_put_contents(
            $this->dir . '/0001_create_a.sql',
            "-- first\nCREATE TABLE a (v TEXT);\nINSERT INTO a (v) VALUES ('first');\n",
        );
        $migrator = new Migrator($this->pdo, $this->dir);

        self::assertSame(['0001_create_a', '0002_add_b'], $migrator->migrate());
        self::assertSame([], $migrator->migrate());

        $rows = $this->pdo->query('SELECT v FROM a ORDER BY rowid');
        self::assertNotFalse($rows);
        self::assertSame(['first', 'second'], $rows->fetchAll(PDO::FETCH_COLUMN));
    }

    public function testEmptyDirectoryIsFine(): void
    {
        self::assertSame([], (new Migrator($this->pdo, $this->dir))->migrate());
    }

    public function testRejectsBadFileName(): void
    {
        file_put_contents($this->dir . '/init.sql', 'SELECT 1;');

        $this->expectException(RuntimeException::class);
        (new Migrator($this->pdo, $this->dir))->migrate();
    }

    public function testSplitStatements(): void
    {
        $sql = "CREATE TABLE x (a INT);\n-- comment;\n\nINSERT INTO x VALUES (1);\n";

        self::assertSame(
            ['CREATE TABLE x (a INT)', 'INSERT INTO x VALUES (1)'],
            Migrator::splitStatements($sql),
        );
    }
}

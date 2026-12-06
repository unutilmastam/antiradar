<?php

declare(strict_types=1);

namespace Ogoh\Tests\Integration;

use Ogoh\Sql;
use DateTimeImmutable;
use DateTimeZone;
use Ogoh\Config;
use Ogoh\Database;
use Ogoh\FixedClock;
use Ogoh\Migration\Migrator;
use PDO;
use PHPUnit\Framework\TestCase;

/**
 * Runs against a real MySQL/MariaDB (CI service, DB_* environment). Skipped without DB_HOST.
 * Every test starts from an empty, freshly migrated database.
 */
abstract class DatabaseTestCase extends TestCase
{
    protected PDO $pdo;
    protected FixedClock $clock;
    protected Config $config;
    protected string $snapshotDir;
    protected string $storageDir;

    protected function setUp(): void
    {
        if (getenv('DB_HOST') === false || getenv('DB_HOST') === '') {
            self::markTestSkipped('DB_HOST not set: integration tests need MySQL');
        }
        $this->snapshotDir = sys_get_temp_dir() . '/ogoh-snapshots-' . bin2hex(random_bytes(4));
        $this->storageDir = sys_get_temp_dir() . '/ogoh-storage-' . bin2hex(random_bytes(4));
        $this->config = new Config(dirname(__DIR__, 2), [
            'DB_HOST' => (string) getenv('DB_HOST'),
            'DB_PORT' => getenv('DB_PORT') ?: '3306',
            'DB_NAME' => (string) getenv('DB_NAME'),
            'DB_USER' => (string) getenv('DB_USER'),
            'DB_PASS' => (string) getenv('DB_PASS'),
            'APP_KEY' => base64_encode(str_repeat("\x07", 32)),
            'SNAPSHOT_DIR' => $this->snapshotDir,
            'STORAGE_DIR' => $this->storageDir,
        ]);
        $this->pdo = Database::connect($this->config);
        $this->pdo->exec('SET FOREIGN_KEY_CHECKS = 0');
        foreach (Sql::query($this->pdo, 'SHOW TABLES')->fetchAll(PDO::FETCH_COLUMN) ?: [] as $table) {
            $this->pdo->exec('DROP TABLE `' . $table . '`');
        }
        $this->pdo->exec('SET FOREIGN_KEY_CHECKS = 1');
        (new Migrator($this->pdo, dirname(__DIR__, 2) . '/migrations'))->migrate();
        $this->clock = new FixedClock(new DateTimeImmutable('2026-12-05 12:00:00', new DateTimeZone('UTC')));
    }

    protected function tearDown(): void
    {
        if (isset($this->snapshotDir)) {
            self::removeTree($this->snapshotDir);
        }
        if (isset($this->storageDir)) {
            self::removeTree($this->storageDir);
        }
    }

    private static function removeTree(string $dir): void
    {
        foreach (glob($dir . '/{,.}*', GLOB_BRACE) ?: [] as $path) {
            if (is_file($path)) {
                unlink($path);
            } elseif (is_dir($path) && !in_array(basename($path), ['.', '..'], true)) {
                self::removeTree($path);
            }
        }
        if (is_dir($dir)) {
            rmdir($dir);
        }
    }

    protected function insertCamera(
        string $status,
        float $confidence,
        int $version,
        float $lat = 41.3,
        float $lng = 69.2,
        int $flags = 0,
        ?string $country = 'UZ',
    ): int {
        $this->pdo->prepare(
            'INSERT INTO cameras (type, lat, lng, cell, heading, speed_limit, confidence, status, flags, version,'
            . " country, created_at, updated_at) VALUES ('SPEED_FIXED', ?, ?, ?, 90, 70, ?, ?, ?, ?, ?, NOW(), NOW())",
        )->execute([$lat, $lng, \Ogoh\Geo\Geo::cell($lat, $lng), $confidence, $status, $flags, $version, $country]);

        return (int) $this->pdo->lastInsertId();
    }

    protected function setVersion(int $version): void
    {
        $this->pdo->prepare("UPDATE meta SET v = ? WHERE k = 'global_version'")->execute([(string) $version]);
    }

    /** @return array<string, mixed> */
    protected function camera(int $id): array
    {
        $find = $this->pdo->prepare('SELECT * FROM cameras WHERE id = ?');
        $find->execute([$id]);
        $row = $find->fetch();
        self::assertIsArray($row);

        return $row;
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Migration;

use PDO;
use RuntimeException;

/**
 * Applies migrations/NNNN_name.sql files in order and records them in schema_migrations.
 *
 * Statements are split on a semicolon at the end of a line, so migration files must not
 * contain stored procedures or triggers with inner semicolons at line ends.
 */
final class Migrator
{
    public function __construct(
        private readonly PDO $pdo,
        private readonly string $directory,
    ) {
    }

    /**
     * @return list<string> versions applied by this run
     */
    public function migrate(): array
    {
        $this->ensureTable();
        $applied = $this->applied();
        $done = [];

        foreach ($this->available() as $version => $file) {
            if (isset($applied[$version])) {
                continue;
            }
            $sql = file_get_contents($file);
            if ($sql === false) {
                throw new RuntimeException("Cannot read migration {$file}");
            }
            foreach (self::splitStatements($sql) as $statement) {
                $this->pdo->exec($statement);
            }
            $insert = $this->pdo->prepare('INSERT INTO schema_migrations (version, applied_at) VALUES (?, ?)');
            $insert->execute([$version, gmdate('Y-m-d H:i:s')]);
            $done[] = $version;
        }

        return $done;
    }

    /**
     * @return array<string, string> version => absolute path, sorted by version
     */
    public function available(): array
    {
        $files = glob($this->directory . '/*.sql');
        $result = [];
        foreach ($files === false ? [] : $files as $file) {
            $name = basename($file, '.sql');
            if (preg_match('/^\d{4}_[a-z0-9_]+$/', $name) !== 1) {
                throw new RuntimeException("Bad migration name: {$name}.sql (expected NNNN_name.sql)");
            }
            $result[$name] = $file;
        }
        ksort($result, SORT_STRING);

        return $result;
    }

    /**
     * @return list<string>
     */
    public static function splitStatements(string $sql): array
    {
        $withoutComments = preg_replace('/^\s*--.*$/m', '', $sql) ?? $sql;
        $parts = preg_split('/;\s*$/m', $withoutComments) ?: [];

        return array_values(array_filter(
            array_map('trim', $parts),
            static fn (string $part): bool => $part !== '',
        ));
    }

    private function ensureTable(): void
    {
        $this->pdo->exec(
            'CREATE TABLE IF NOT EXISTS schema_migrations ('
            . 'version VARCHAR(191) NOT NULL PRIMARY KEY, '
            . 'applied_at DATETIME NOT NULL)',
        );
    }

    /**
     * @return array<string, true>
     */
    private function applied(): array
    {
        $result = [];
        $statement = $this->pdo->query('SELECT version FROM schema_migrations');
        if ($statement === false) {
            return $result;
        }
        foreach ($statement->fetchAll(PDO::FETCH_COLUMN) as $version) {
            $result[(string) $version] = true;
        }

        return $result;
    }
}

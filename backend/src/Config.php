<?php

declare(strict_types=1);

namespace Ogoh;

use Dotenv\Dotenv;

/**
 * Immutable application configuration read from the environment (.env on the server).
 */
final class Config
{
    /**
     * @param array<string, string> $values
     */
    public function __construct(
        public readonly string $rootDir,
        private readonly array $values,
    ) {
    }

    public static function load(string $rootDir): self
    {
        if (is_file($rootDir . '/.env')) {
            Dotenv::createImmutable($rootDir)->safeLoad();
        }

        $values = [];
        foreach (array_merge($_SERVER, $_ENV) as $key => $value) {
            if (is_string($key) && is_string($value)) {
                $values[$key] = $value;
            }
        }

        return new self($rootDir, $values);
    }

    public function get(string $key, string $default = ''): string
    {
        return $this->values[$key] ?? $default;
    }

    /** Writable files outside public/ (crash reports, release info, one-time codes). */
    public function storageDir(): string
    {
        return $this->get('STORAGE_DIR', $this->rootDir . '/storage');
    }

    public function bool(string $key): bool
    {
        return filter_var($this->get($key, 'false'), FILTER_VALIDATE_BOOLEAN);
    }

    public function debug(): bool
    {
        return $this->bool('APP_DEBUG');
    }
}

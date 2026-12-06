<?php

declare(strict_types=1);

namespace Ogoh\Admin;

/**
 * One-time code for /admin/setup (docs/SETUP.md §3). The first deploy writes it to
 * storage/admin-setup.txt; only someone with cPanel access can read it. Used once.
 */
final class SetupToken
{
    private const MIN_LENGTH = 32;

    public function __construct(private readonly string $file)
    {
    }

    public function available(): bool
    {
        return strlen($this->value()) >= self::MIN_LENGTH;
    }

    public function matches(string $code): bool
    {
        return $this->available() && hash_equals($this->value(), trim($code));
    }

    public function consume(): void
    {
        if (is_file($this->file)) {
            unlink($this->file);
        }
    }

    private function value(): string
    {
        return is_file($this->file) ? trim((string) file_get_contents($this->file)) : '';
    }
}

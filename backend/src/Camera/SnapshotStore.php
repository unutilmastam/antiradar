<?php

declare(strict_types=1);

namespace Ogoh\Camera;

use RuntimeException;

/**
 * Ready-made gzip snapshots in storage/snapshots (docs/04-backend-api.md §1: served with readfile,
 * never rebuilt per request). Files are written to a temp name and renamed, so readers never see
 * a half-written file.
 */
final class SnapshotStore
{
    private const POINTER = 'current.txt';

    private const REGIONS = 'regions.json';

    public function __construct(private readonly string $dir)
    {
    }

    /** The store of one country pack: `<dir>/<cc>/` (04 §3.2a). */
    public function country(string $code): self
    {
        return new self($this->dir . '/' . $code);
    }

    /**
     * The pack list served by GET /v1/regions, written after the country snapshots.
     *
     * @param array{version: int, regions: list<array<string, mixed>>} $regions
     */
    public function writeRegions(array $regions): void
    {
        $this->ensureDir();
        $this->atomicWrite(self::REGIONS, json_encode($regions, JSON_UNESCAPED_SLASHES | JSON_THROW_ON_ERROR));
    }

    /** @return array{version: int, regions: list<array<string, mixed>>}|null */
    public function regions(): ?array
    {
        $json = @file_get_contents($this->dir . '/' . self::REGIONS);
        $data = $json === false ? null : json_decode($json, true);
        if (!is_array($data) || !is_int($data['version'] ?? null) || !is_array($data['regions'] ?? null)) {
            return null;
        }
        /** @var array{version: int, regions: list<array<string, mixed>>} $data */
        return $data;
    }

    /**
     * @param array{version: int} $snapshot
     */
    public function write(array $snapshot): string
    {
        $this->ensureDir();
        $name = sprintf('snapshot-%d.json.gz', $snapshot['version']);
        $json = json_encode($snapshot, JSON_UNESCAPED_SLASHES | JSON_PRESERVE_ZERO_FRACTION | JSON_THROW_ON_ERROR);
        $gz = gzencode($json, 9);
        if ($gz === false) {
            throw new RuntimeException('gzencode failed');
        }
        $this->atomicWrite($name, $gz);
        $previous = $this->current();
        $this->atomicWrite(self::POINTER, $name);
        $this->cleanup([$name, $previous['file'] ?? '']);

        return $this->dir . '/' . $name;
    }

    /**
     * @return array{version: int, file: string, path: string}|null
     */
    public function current(): ?array
    {
        $pointer = @file_get_contents($this->dir . '/' . self::POINTER);
        if ($pointer === false || preg_match('/^snapshot-(\d+)\.json\.gz$/', trim($pointer), $m) !== 1) {
            return null;
        }
        $path = $this->dir . '/' . trim($pointer);
        if (!is_file($path)) {
            return null;
        }

        return ['version' => (int) $m[1], 'file' => trim($pointer), 'path' => $path];
    }

    private function ensureDir(): void
    {
        if (!is_dir($this->dir) && !mkdir($this->dir, 0750, true) && !is_dir($this->dir)) {
            throw new RuntimeException("Cannot create {$this->dir}");
        }
    }

    private function atomicWrite(string $name, string $content): void
    {
        $tmp = $this->dir . '/.' . $name . '.' . bin2hex(random_bytes(4)) . '.tmp';
        if (file_put_contents($tmp, $content) === false || !rename($tmp, $this->dir . '/' . $name)) {
            @unlink($tmp);
            throw new RuntimeException("Cannot write {$name}");
        }
    }

    /**
     * Keeps the new and the previous snapshot (a download may still be reading it).
     *
     * @param list<string> $keep
     */
    private function cleanup(array $keep): void
    {
        foreach (glob($this->dir . '/snapshot-*.json.gz') ?: [] as $path) {
            if (!in_array(basename($path), $keep, true)) {
                @unlink($path);
            }
        }
    }
}

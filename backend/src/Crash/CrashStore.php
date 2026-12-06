<?php

declare(strict_types=1);

namespace Ogoh\Crash;

use DateTimeImmutable;

/**
 * ACRA reports as files (docs/04-backend-api.md §3.9): one directory per UTC day, 30 days
 * kept (pruned on the first report of a day and by the daily `cleanup` job). Only a few known
 * fields are read back for the admin list.
 */
final class CrashStore
{
    public const MAX_BYTES = 262144;
    public const KEEP_DAYS = 30;
    private const DAY = '/^\d{4}-\d{2}-\d{2}$/';

    public function __construct(private readonly string $dir)
    {
    }

    /** @param array<mixed> $report */
    public function save(array $report, DateTimeImmutable $now): string
    {
        $day = $now->format('Y-m-d');
        $path = $this->dir . '/' . $day;
        if (!is_dir($path)) {
            mkdir($path, 0700, true);
            $this->prune($now);
        }
        $id = bin2hex(random_bytes(16));
        $json = (string) json_encode(
            ['received_at' => $now->format(DATE_ATOM), 'report' => $report],
            JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES,
        );
        file_put_contents($path . '/' . $id . '.json', $json, LOCK_EX);

        return $id;
    }

    /**
     * Newest first.
     *
     * @return list<array{id: string, received_at: string, app: string, android: string, device: string,
     *     stack: string}>
     */
    public function latest(int $limit): array
    {
        $files = glob($this->dir . '/*/*.json') ?: [];
        usort($files, static fn (string $a, string $b): int => filemtime($b) <=> filemtime($a));
        $rows = [];
        foreach (array_slice($files, 0, $limit) as $file) {
            $data = json_decode((string) file_get_contents($file), true);
            $report = is_array($data) && is_array($data['report'] ?? null) ? $data['report'] : [];
            $text = static fn (string $key): string => is_scalar($report[$key] ?? null) ? (string) $report[$key] : '';
            $rows[] = [
                'id' => basename($file, '.json'),
                'received_at' => is_array($data) && is_string($data['received_at'] ?? null) ? $data['received_at'] : '',
                'app' => trim($text('APP_VERSION_NAME') . ' (' . $text('APP_VERSION_CODE') . ')'),
                'android' => $text('ANDROID_VERSION'),
                'device' => trim($text('BRAND') . ' ' . $text('PHONE_MODEL')),
                'stack' => $text('STACK_TRACE'),
            ];
        }

        return $rows;
    }

    /** Removes day directories older than KEEP_DAYS; returns how many. */
    public function prune(DateTimeImmutable $now): int
    {
        $oldest = $now->modify('-' . self::KEEP_DAYS . ' days')->format('Y-m-d');
        $removed = 0;
        foreach (is_dir($this->dir) ? (scandir($this->dir) ?: []) : [] as $day) {
            if (preg_match(self::DAY, $day) === 1 && $day < $oldest) {
                array_map('unlink', glob($this->dir . '/' . $day . '/*.json') ?: []);
                rmdir($this->dir . '/' . $day);
                $removed++;
            }
        }

        return $removed;
    }
}

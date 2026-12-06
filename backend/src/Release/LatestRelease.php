<?php

declare(strict_types=1);

namespace Ogoh\Release;

/**
 * The newest APK for phones without Play (docs/04-backend-api.md §3.8). The android CI job
 * uploads `storage/app/latest.json` next to the file in public/downloads/.
 */
final class LatestRelease
{
    public function __construct(private readonly string $file)
    {
    }

    /**
     * @return array{version_code: int, version_name: string, url: string, sha256: string, notes_uz: string,
     *     notes_ru: string}|null
     */
    public function read(): ?array
    {
        if (!is_file($this->file)) {
            return null;
        }
        $data = json_decode((string) file_get_contents($this->file), true);
        if (!is_array($data)) {
            return null;
        }
        $code = $data['version_code'] ?? null;
        $name = $data['version_name'] ?? null;
        $url = $data['url'] ?? null;
        $sha = $data['sha256'] ?? null;
        if (
            !is_int($code) || $code <= 0 || !is_string($name) || !is_string($url)
            || !str_starts_with($url, 'https://') || !is_string($sha) || preg_match('/^[0-9a-f]{64}$/', $sha) !== 1
        ) {
            return null;
        }

        return [
            'version_code' => $code,
            'version_name' => $name,
            'url' => $url,
            'sha256' => $sha,
            'notes_uz' => is_string($data['notes_uz'] ?? null) ? $data['notes_uz'] : '',
            'notes_ru' => is_string($data['notes_ru'] ?? null) ? $data['notes_ru'] : '',
        ];
    }
}

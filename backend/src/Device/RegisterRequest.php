<?php

declare(strict_types=1);

namespace Ogoh\Device;

use InvalidArgumentException;

/**
 * Validated body of POST /v1/devices/register.
 */
final class RegisterRequest
{
    private const UUID_V4 = '/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/';

    private function __construct(
        public readonly string $installId,
        public readonly string $platform,
        public readonly ?int $osVersion,
        public readonly ?string $model,
        public readonly ?string $appVersion,
        public readonly bool $headUnit,
    ) {
    }

    /**
     * @param mixed $body parsed JSON body
     * @throws InvalidArgumentException with a message safe to return to the client
     */
    public static function fromBody(mixed $body): self
    {
        if (!is_array($body)) {
            throw new InvalidArgumentException('JSON object expected');
        }
        $installId = $body['install_id'] ?? null;
        if (!is_string($installId) || preg_match(self::UUID_V4, strtolower($installId)) !== 1) {
            throw new InvalidArgumentException('install_id must be a UUID v4');
        }
        if (($body['platform'] ?? null) !== 'android') {
            throw new InvalidArgumentException('platform must be "android"');
        }
        $os = $body['os'] ?? null;
        if ($os !== null && (!is_int($os) || $os < 1 || $os > 1000)) {
            throw new InvalidArgumentException('os must be an API level');
        }

        return new self(
            strtolower($installId),
            'android',
            $os,
            self::optionalString($body, 'model', 64),
            self::optionalString($body, 'app_version', 16),
            ($body['head_unit'] ?? false) === true,
        );
    }

    /**
     * @param array<mixed> $body
     */
    private static function optionalString(array $body, string $key, int $maxLength): ?string
    {
        $value = $body[$key] ?? null;
        if ($value === null) {
            return null;
        }
        if (!is_string($value)) {
            throw new InvalidArgumentException("{$key} must be a string");
        }

        return mb_substr($value, 0, $maxLength);
    }
}

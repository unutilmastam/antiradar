<?php

declare(strict_types=1);

namespace Ogoh\Security;

/**
 * Request signature from docs/04-backend-api.md §2.2.
 *
 * The HMAC key is the raw 32-byte device secret (the client receives it base64-encoded).
 * The same test vector is checked on the client (core:network RequestSignerTest).
 */
final class RequestSignature
{
    public const MAX_SKEW_SECONDS = 300;

    public static function canonical(string $method, string $target, int $timestamp, string $body): string
    {
        return strtoupper($method) . "\n" . $target . "\n" . $timestamp . "\n" . hash('sha256', $body);
    }

    public static function sign(string $secret, string $method, string $target, int $timestamp, string $body): string
    {
        return hash_hmac('sha256', self::canonical($method, $target, $timestamp, $body), $secret);
    }

    public static function verify(
        string $secret,
        string $signature,
        string $method,
        string $target,
        int $timestamp,
        string $body,
    ): bool {
        return hash_equals(self::sign($secret, $method, $target, $timestamp, $body), strtolower($signature));
    }
}

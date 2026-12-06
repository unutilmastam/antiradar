<?php

declare(strict_types=1);

namespace Ogoh\Admin;

/**
 * Time-based one-time passwords (RFC 6238: HMAC-SHA1, 30 s, 6 digits), as Google Authenticator
 * and similar apps expect. Secrets are Base32 (RFC 4648) without padding.
 */
final class Totp
{
    private const ALPHABET = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
    private const STEP = 30;
    private const DIGITS = 6;

    public static function newSecret(): string
    {
        return self::base32(random_bytes(20));
    }

    public static function code(string $secret, int $time): string
    {
        $counter = pack('N2', 0, intdiv($time, self::STEP));
        $hash = hash_hmac('sha1', $counter, self::decode($secret), true);
        $offset = ord($hash[19]) & 0x0F;
        $value = ((ord($hash[$offset]) & 0x7F) << 24) | (ord($hash[$offset + 1]) << 16)
            | (ord($hash[$offset + 2]) << 8) | ord($hash[$offset + 3]);

        return str_pad((string) ($value % 10 ** self::DIGITS), self::DIGITS, '0', STR_PAD_LEFT);
    }

    /** Accepts the current step and one on either side (phone clocks drift). */
    public static function verify(string $secret, string $code, int $time): bool
    {
        $code = preg_replace('/\s+/', '', $code) ?? '';
        if (preg_match('/^\d{6}$/', $code) !== 1) {
            return false;
        }
        foreach ([-1, 0, 1] as $step) {
            if (hash_equals(self::code($secret, $time + $step * self::STEP), $code)) {
                return true;
            }
        }

        return false;
    }

    /** otpauth:// link for an authenticator app (typed in by hand on a phone). */
    public static function uri(string $secret, string $login): string
    {
        return sprintf('otpauth://totp/OGOH:%s?secret=%s&issuer=OGOH', rawurlencode($login), $secret);
    }

    public static function base32(string $bytes): string
    {
        $bits = '';
        foreach (str_split($bytes) as $byte) {
            $bits .= str_pad(decbin(ord($byte)), 8, '0', STR_PAD_LEFT);
        }
        $out = '';
        foreach (str_split($bits, 5) as $chunk) {
            $out .= self::ALPHABET[bindec(str_pad($chunk, 5, '0'))];
        }

        return $out;
    }

    public static function decode(string $secret): string
    {
        $bits = '';
        foreach (str_split(strtoupper(rtrim($secret, '='))) as $char) {
            $index = strpos(self::ALPHABET, $char);
            if ($index !== false) {
                $bits .= str_pad(decbin($index), 5, '0', STR_PAD_LEFT);
            }
        }
        $out = '';
        foreach (str_split($bits, 8) as $byte) {
            if (strlen($byte) === 8) {
                $out .= chr((int) bindec($byte));
            }
        }

        return $out;
    }
}

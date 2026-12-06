<?php

declare(strict_types=1);

namespace Ogoh\Security;

use RuntimeException;

/**
 * AES-256-GCM with the server APP_KEY (docs/05-database.md: devices.secret_enc).
 * Layout: nonce (12) | tag (16) | ciphertext. Associated data binds a value to its row.
 */
final class SecretBox
{
    private const CIPHER = 'aes-256-gcm';
    private const NONCE_BYTES = 12;
    private const TAG_BYTES = 16;

    private readonly string $key;

    public function __construct(string $base64Key)
    {
        $key = base64_decode($base64Key, true);
        if ($key === false || strlen($key) !== 32) {
            throw new RuntimeException('APP_KEY must be 32 random bytes, base64-encoded (docs/SETUP.md)');
        }
        $this->key = $key;
    }

    public function encrypt(string $plain, string $associatedData): string
    {
        $nonce = random_bytes(self::NONCE_BYTES);
        $tag = '';
        $cipher = openssl_encrypt(
            $plain,
            self::CIPHER,
            $this->key,
            OPENSSL_RAW_DATA,
            $nonce,
            $tag,
            $associatedData,
            self::TAG_BYTES,
        );
        if ($cipher === false) {
            throw new RuntimeException('Encryption failed');
        }

        return $nonce . $tag . $cipher;
    }

    /** Returns null when the value was tampered with or belongs to another row. */
    public function decrypt(string $sealed, string $associatedData): ?string
    {
        if (strlen($sealed) < self::NONCE_BYTES + self::TAG_BYTES) {
            return null;
        }
        $nonce = substr($sealed, 0, self::NONCE_BYTES);
        $tag = substr($sealed, self::NONCE_BYTES, self::TAG_BYTES);
        $cipher = substr($sealed, self::NONCE_BYTES + self::TAG_BYTES);
        $plain = openssl_decrypt($cipher, self::CIPHER, $this->key, OPENSSL_RAW_DATA, $nonce, $tag, $associatedData);

        return $plain === false ? null : $plain;
    }
}

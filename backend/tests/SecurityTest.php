<?php

declare(strict_types=1);

namespace Ogoh\Tests;

use Ogoh\Security\RequestSignature;
use Ogoh\Security\SecretBox;
use PHPUnit\Framework\TestCase;
use RuntimeException;

final class SecurityTest extends TestCase
{
    /** Shared with the Android client test (core:network RequestSignerTest). */
    public function testSignatureVectors(): void
    {
        self::assertSame(
            'f456b4dec7a2d5decd118b28be7b807b0e73dd4c2957f456d58a86032b322e5b',
            RequestSignature::sign(str_repeat("\x01", 32), 'GET', '/v1/cameras/delta?since=18200', 1733400000, ''),
        );
        self::assertSame(
            'b36730aac8a2ef7a95d4d8c418e6019fcc1aa1cf5ed70189739e4383598c351a',
            RequestSignature::sign(str_repeat("\xab", 32), 'POST', '/v1/reports', 1733401900, '{"a":1}'),
        );
    }

    public function testVerifyRejectsAnyChange(): void
    {
        $secret = random_bytes(32);
        $target = '/v1/cameras/delta?since=1';
        $sig = RequestSignature::sign($secret, 'GET', $target, 100, '');
        self::assertTrue(RequestSignature::verify($secret, strtoupper($sig), 'GET', $target, 100, ''));
        self::assertFalse(RequestSignature::verify($secret, $sig, 'GET', '/v1/cameras/delta?since=0', 100, ''));
        self::assertFalse(RequestSignature::verify($secret, $sig, 'GET', $target, 101, ''));
        self::assertFalse(RequestSignature::verify(random_bytes(32), $sig, 'GET', $target, 100, ''));
    }

    public function testSecretBoxRoundTripAndBinding(): void
    {
        $box = new SecretBox(base64_encode(random_bytes(32)));
        $sealed = $box->encrypt('secret', 'd_one');
        self::assertSame('secret', $box->decrypt($sealed, 'd_one'));
        self::assertNull($box->decrypt($sealed, 'd_two'));
        $sealed[20] = $sealed[20] === 'x' ? 'y' : 'x';
        self::assertNull($box->decrypt($sealed, 'd_one'));
        self::assertLessThanOrEqual(128, strlen($box->encrypt(random_bytes(32), 'd_one')));
    }

    public function testSecretBoxNeedsA32ByteKey(): void
    {
        $this->expectException(RuntimeException::class);
        new SecretBox('');
    }
}

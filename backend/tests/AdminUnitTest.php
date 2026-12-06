<?php

declare(strict_types=1);

namespace Ogoh\Tests;

use Ogoh\Admin\ConfidenceChart;
use Ogoh\Admin\Http\LoginAction;
use Ogoh\Admin\Totp;
use Ogoh\Admin\View;
use PHPUnit\Framework\Attributes\DataProvider;
use PHPUnit\Framework\TestCase;

final class AdminUnitTest extends TestCase
{
    /** RFC 6238 appendix B, SHA-1 key "12345678901234567890", last 6 digits. */
    private const RFC_SECRET = 'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ';

    /** @return list<array{int, string}> */
    public static function rfcVectors(): array
    {
        return [[59, '287082'], [1111111109, '081804'], [1111111111, '050471'], [1234567890, '005924'],
            [2000000000, '279037'], [20000000000, '353130']];
    }

    #[DataProvider('rfcVectors')]
    public function testTotpMatchesRfc6238(int $time, string $code): void
    {
        self::assertSame($code, Totp::code(self::RFC_SECRET, $time));
    }

    public function testTotpAcceptsOneStepOfDriftOnly(): void
    {
        $secret = Totp::newSecret();
        $now = 1_700_000_000;
        $code = Totp::code($secret, $now);
        $results = [
            Totp::verify($secret, Totp::code($secret, $now - 30), $now),
            Totp::verify($secret, Totp::code($secret, $now + 30), $now),
            Totp::verify($secret, substr($code, 0, 3) . ' ' . substr($code, 3), $now),
            Totp::verify($secret, Totp::code($secret, $now - 90), $now),
            Totp::verify($secret, 'abcdef', $now),
            Totp::verify($secret, '', $now),
        ];

        self::assertSame([true, true, true, false, false, false], $results);
    }

    public function testBase32RoundTripAndSecretShape(): void
    {
        $secret = Totp::newSecret();

        self::assertMatchesRegularExpression('/^[A-Z2-7]{32}$/', $secret);
        self::assertSame('12345678901234567890', Totp::decode(self::RFC_SECRET));
        self::assertSame(self::RFC_SECRET, Totp::base32('12345678901234567890'));
        self::assertStringStartsWith('otpauth://totp/OGOH:ali?secret=', Totp::uri($secret, 'ali'));
    }

    public function testEscaping(): void
    {
        self::assertSame('&lt;script&gt;&quot;x&#039;', View::e('<script>"x\''));
        self::assertSame('', View::e(null));
        self::assertSame('0.5', View::e(0.5));
        self::assertSame('{&quot;a&quot;:1}', View::e(['a' => 1]));
    }

    public function testConfidenceHistoryReplaysTheLogBackwards(): void
    {
        $series = ConfidenceChart::series(0.9, [['delta' => 0.4], ['delta' => '0.2'], ['delta' => -0.1]]);

        self::assertEqualsWithDelta([0.4, 0.3, 0.5, 0.9], $series, 1e-9);
        self::assertSame('0.0,72.0 200.0,84.0 400.0,60.0 600.0,12.0', ConfidenceChart::points($series));
        self::assertSame('0.0,60.0', ConfidenceChart::points([0.5]));
    }

    public function testIpKeyFitsRateLimitColumnAndHidesTheAddress(): void
    {
        $key = LoginAction::ipKey('203.0.113.7');

        self::assertSame(24, strlen($key));
        self::assertStringNotContainsString('203.0.113.7', $key);
        self::assertNotSame($key, LoginAction::ipKey('203.0.113.8'));
    }
}

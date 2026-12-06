<?php

declare(strict_types=1);

namespace Ogoh\Tests\Integration;

use Ogoh\AppFactory;
use Ogoh\Crash\CrashStore;
use Ogoh\Job\CleanupJob;
use Ogoh\Sql;
use Psr\Http\Message\ResponseInterface;
use Slim\Psr7\Factory\ServerRequestFactory;
use Slim\Psr7\Factory\StreamFactory;

/** Phase 11: app updates, crash reports, the first admin, privacy page and retention. */
final class ReleaseTest extends DatabaseTestCase
{
    private const SHA = 'a3f1c0d2e4b5a6978877665544332211a3f1c0d2e4b5a6978877665544332211';

    public function testLatestAppIsEmptyUntilPublished(): void
    {
        self::assertSame(204, $this->request('GET', '/v1/app/latest')->getStatusCode());

        $this->writeStorage('app/latest.json', (string) json_encode([
            'version_code' => 1100,
            'version_name' => '1.1.0',
            'url' => 'https://ogoh.itcode.uz/downloads/ogoh-1.1.0.apk',
            'sha256' => self::SHA,
            'notes_uz' => 'Laser modul',
        ]));
        $response = $this->request('GET', '/v1/app/latest');
        $body = json_decode((string) $response->getBody(), true);

        self::assertSame(200, $response->getStatusCode());
        self::assertIsArray($body);
        self::assertSame(['version_code' => 1100, 'version_name' => '1.1.0'], array_slice($body, 0, 2));
        self::assertSame('', $body['notes_ru']);

        $this->writeStorage('app/latest.json', '{"version_code": 3, "url": "http://insecure/x.apk"}');
        $invalid = $this->request('GET', '/v1/app/latest');
        self::assertSame(204, $invalid->getStatusCode(), 'invalid file is ignored');
    }

    public function testCrashReportsAreStoredListedAndLimited(): void
    {
        $report = [
            'APP_VERSION_NAME' => '1.1.0',
            'APP_VERSION_CODE' => 1100,
            'ANDROID_VERSION' => '10',
            'BRAND' => 'Teyes',
            'PHONE_MODEL' => 'CC3',
            'STACK_TRACE' => "java.lang.IllegalStateException: x\n\tat a.b",
        ];
        self::assertSame(204, $this->request('POST', '/v1/crash', (string) json_encode($report))->getStatusCode());
        self::assertSame(400, $this->request('POST', '/v1/crash', '[1, 2]')->getStatusCode());
        self::assertSame(400, $this->request('POST', '/v1/crash', 'not json')->getStatusCode());
        self::assertSame(413, $this->request('POST', '/v1/crash', str_repeat('x', CrashStore::MAX_BYTES + 1))
            ->getStatusCode());

        $rows = (new CrashStore($this->storageDir . '/crash'))->latest(10);
        self::assertCount(1, $rows);
        $first = $rows[0];
        self::assertSame(['1.1.0 (1100)', '10', 'Teyes CC3'], [$first['app'], $first['android'], $first['device']]);

        $statuses = [];
        for ($i = 0; $i < 30; $i++) {
            $statuses[] = $this->request('POST', '/v1/crash', '{"STACK_TRACE": "x"}')->getStatusCode();
        }
        self::assertSame(429, end($statuses), '30 per hour per address, 4 already used');
        self::assertSame(204, $this->request('POST', '/v1/crash', '{"a": 1}', '198.51.100.9')->getStatusCode());
    }

    public function testFirstAdminNeedsTheDeployCodeAndWorksOnce(): void
    {
        self::assertSame(404, $this->request('GET', '/admin/setup')->getStatusCode(), 'no code file');

        $code = bin2hex(random_bytes(24));
        $this->writeStorage('admin-setup.txt', $code . "\n");
        self::assertSame(200, $this->request('GET', '/admin/setup')->getStatusCode());

        $wrong = $this->form('/admin/setup', ['code' => 'nope', 'login' => 'ali', 'password' => 'long enough pass']);
        $short = $this->form('/admin/setup', ['code' => $code, 'login' => 'ali', 'password' => 'short']);
        $ok = $this->form('/admin/setup', ['code' => $code, 'login' => 'ali', 'password' => 'long enough pass']);

        self::assertSame([403, 400, 200], [$wrong->getStatusCode(), $short->getStatusCode(), $ok->getStatusCode()]);
        self::assertStringContainsString('otpauth://totp/OGOH:ali', (string) $ok->getBody());
        self::assertFileDoesNotExist($this->storageDir . '/admin-setup.txt');
        self::assertSame('1', (string) Sql::query($this->pdo, 'SELECT COUNT(*) FROM admin_users')->fetchColumn());

        $this->writeStorage('admin-setup.txt', $code);
        self::assertSame(404, $this->request('GET', '/admin/setup')->getStatusCode(), 'closed once an admin exists');
    }

    public function testPrivacyPageInBothLanguages(): void
    {
        $response = $this->request('GET', '/privacy');
        $html = (string) $response->getBody();

        self::assertSame(200, $response->getStatusCode());
        self::assertStringContainsString('Maxfiylik siyosati', $html);
        self::assertStringContainsString('Политика конфиденциальности', $html);
        self::assertStringNotContainsString('mailto:', $html, 'no contact configured');
    }

    public function testCleanupKeepsOnlyThePromisedPeriods(): void
    {
        $now = $this->clock->now();
        $insert = $this->pdo->prepare(
            'INSERT INTO rate_limits (device_id, bucket, window_start, count) VALUES (?, ?, ?, 1)',
        );
        $insert->execute(['d1', 'tel_hour', $now->modify('-91 days')->format('Y-m-d H:i:s')]);
        $insert->execute(['d1', 'tel_hour', $now->modify('-89 days')->format('Y-m-d H:i:s')]);
        $brake = $this->pdo->prepare(
            'INSERT INTO brake_events (device_id, lat, lng, cell, heading, v0, vmin, v1, accuracy, hour_ts, created_at)'
            . ' VALUES (?, 41.3, 69.2, 1, 90, 80, 50, 70, 5, ?, ?)',
        );
        foreach ([31, 29] as $days) {
            $at = $now->modify("-{$days} days")->format('Y-m-d H:i:s');
            $brake->execute(['d1', $at, $at]);
        }
        $crashes = new CrashStore($this->storageDir . '/crash');
        $crashes->save(['old' => 1], $now->modify('-31 days'));
        $crashes->save(['new' => 1], $now->modify('-1 day'));

        $summary = (new CleanupJob($this->pdo, $crashes))->run($now);

        self::assertSame('brake_events 1, rate_limits 1, telemetry_batches 0, crash days 1', $summary);
        self::assertCount(1, $crashes->latest(10));
    }

    private function writeStorage(string $path, string $content): void
    {
        $file = $this->storageDir . '/' . $path;
        if (!is_dir(dirname($file))) {
            mkdir(dirname($file), 0700, true);
        }
        file_put_contents($file, $content);
    }

    /** @param array<string, string> $fields */
    private function form(string $target, array $fields): ResponseInterface
    {
        $request = (new ServerRequestFactory())
            ->createServerRequest('POST', 'https://ogoh.itcode.uz' . $target, ['REMOTE_ADDR' => '203.0.113.7'])
            ->withHeader('Content-Type', 'application/x-www-form-urlencoded')
            ->withParsedBody($fields);

        return AppFactory::create($this->config, $this->pdo, $this->clock)->handle($request);
    }

    private function request(
        string $method,
        string $target,
        ?string $body = null,
        string $ip = '203.0.113.7',
    ): ResponseInterface {
        $request = (new ServerRequestFactory())
            ->createServerRequest($method, 'https://ogoh.itcode.uz' . $target, ['REMOTE_ADDR' => $ip]);
        if ($body !== null) {
            $request = $request->withHeader('Content-Type', 'application/json')
                ->withBody((new StreamFactory())->createStream($body));
        }

        return AppFactory::create($this->config, $this->pdo, $this->clock)->handle($request);
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Tests\Integration;

use Ogoh\Admin\AdminQueries;
use Ogoh\Admin\AdminUsers;
use Ogoh\Admin\Sessions;
use Ogoh\Admin\Totp;
use Ogoh\AppFactory;
use Ogoh\Job\ScoreJob;
use Ogoh\Sql;
use Psr\Http\Message\ResponseInterface;
use Slim\Psr7\Factory\ServerRequestFactory;

final class AdminPanelTest extends DatabaseTestCase
{
    private const PASSWORD = 'correct horse battery';
    private const IP = '203.0.113.7';

    private string $secret = '';

    protected function setUp(): void
    {
        parent::setUp();
        $this->secret = (new AdminUsers($this->pdo))->create('ali', self::PASSWORD, $this->clock->now());
    }

    public function testPagesNeedALogin(): void
    {
        $page = $this->request('GET', '/admin');
        $post = $this->request('POST', '/admin/camera?id=1', ['action' => 'confirm']);

        self::assertSame([302, '/admin/login', 403], [
            $page->getStatusCode(),
            $page->getHeaderLine('Location'),
            $post->getStatusCode(),
        ]);
    }

    public function testLoginNeedsPasswordAndTotp(): void
    {
        $code = Totp::code($this->secret, $this->clock->now()->getTimestamp());
        $statuses = [
            $this->login('ali', 'wrong password', $code)->getStatusCode(),
            $this->login('ali', self::PASSWORD, '000000' === $code ? '111111' : '000000')->getStatusCode(),
            $this->login('nobody', self::PASSWORD, $code)->getStatusCode(),
        ];
        $ok = $this->login('ali', self::PASSWORD, $code);

        self::assertSame([401, 401, 401], $statuses);
        self::assertSame(302, $ok->getStatusCode());
        $cookie = $ok->getHeaderLine('Set-Cookie');
        self::assertMatchesRegularExpression('/^ogoh_admin=[0-9a-f]{64}; Path=\/admin;/', $cookie);
        foreach (['HttpOnly', 'Secure', 'SameSite=Strict'] as $flag) {
            self::assertStringContainsString($flag, $cookie);
        }
        $stored = Sql::query($this->pdo, 'SELECT token_hash FROM admin_sessions')->fetchColumn();
        self::assertSame(hash('sha256', $this->token($ok)), $stored);
    }

    public function testLoginIsRateLimitedPerAddress(): void
    {
        for ($i = 0; $i < 10; $i++) {
            $this->login('ali', 'wrong password', '000000');
        }
        $code = Totp::code($this->secret, $this->clock->now()->getTimestamp());

        self::assertSame(429, $this->login('ali', self::PASSWORD, $code)->getStatusCode());
        self::assertSame(302, $this->login('ali', self::PASSWORD, $code, '198.51.100.9')->getStatusCode());
    }

    public function testEveryPageRenders(): void
    {
        $id = $this->insertCamera('CANDIDATE', 0.3, 1, flags: 8);
        $token = $this->session();
        $pages = [
            '/admin' => 'id="map"',
            "/admin/camera?id={$id}" => 'Tasdiqlash',
            '/admin/queue' => 'Passiv nomzodlar',
            '/admin/devices' => 'Qurilmalar',
            '/admin/stats' => 'Cron ishlari',
            '/admin/crashes' => 'Hisobot yo',
            '/admin/audit' => 'Amal',
        ];
        foreach ($pages as $path => $text) {
            $response = $this->request('GET', $path, null, $token);
            self::assertSame(200, $response->getStatusCode(), $path . ': ' . $response->getBody());
            self::assertStringContainsString($text, (string) $response->getBody(), $path);
            self::assertStringContainsString("script-src 'self'", $response->getHeaderLine('Content-Security-Policy'));
        }
        $missing = $this->request('GET', '/admin/camera?id=999999', null, $token);
        self::assertSame(404, $missing->getStatusCode());
        self::assertStringContainsString('text/html', $missing->getHeaderLine('Content-Type'));
    }

    public function testMapPointsInABox(): void
    {
        $active = $this->insertCamera('ACTIVE', 0.9, 1);
        $this->insertCamera('REMOVED', 0.0, 1);
        $this->insertCamera('ACTIVE', 0.9, 1, 55.75, 37.6, 0, 'RU');
        $token = $this->session();

        $box = $this->request('GET', '/admin/api/points?bbox=41,69,42,70', null, $token);
        $huge = $this->request('GET', '/admin/api/points?bbox=30,50,50,80', null, $token);

        /** @var array{points: list<list<mixed>>, zoom_in: bool} $data */
        $data = json_decode((string) $box->getBody(), true);
        $points = array_map(static fn (array $p): array => [$p[0], $p[5]], $data['points']);
        self::assertSame([[$active, 'ACTIVE']], $points);
        self::assertStringContainsString('"zoom_in":true', (string) $huge->getBody());
        self::assertSame(400, $this->request('GET', '/admin/api/points?bbox=1,2', null, $token)->getStatusCode());
    }

    public function testPostWithoutCsrfIsRefused(): void
    {
        $id = $this->insertCamera('CANDIDATE', 0.3, 1);
        $token = $this->session();

        $response = $this->request('POST', "/admin/camera?id={$id}", ['action' => 'confirm', '_csrf' => 'x'], $token);

        self::assertSame(403, $response->getStatusCode());
        self::assertSame('CANDIDATE', $this->camera($id)['status']);
    }

    public function testConfirmIsAuditedAndPublished(): void
    {
        $this->setVersion(7);
        $id = $this->insertCamera('CANDIDATE', 0.3, 7);

        $response = $this->action($id, ['action' => 'confirm']);

        self::assertSame(303, $response->getStatusCode());
        self::assertSame("/admin/camera?id={$id}&ok=confirm", $response->getHeaderLine('Location'));
        $camera = $this->camera($id);
        self::assertSame(['ACTIVE', '0.900', 8], [$camera['status'], $camera['confidence'], (int) $camera['version']]);
        self::assertNotNull($camera['activated_at']);
        $log = Sql::query($this->pdo, 'SELECT reason, delta FROM confidence_log')->fetch();
        self::assertSame(['reason' => 'admin', 'delta' => '0.600'], $log);
        $audit = Sql::query($this->pdo, 'SELECT action, target, payload FROM audit_log')->fetch();
        self::assertIsArray($audit);
        self::assertSame(['confirm', "camera:{$id}"], [$audit['action'], $audit['target']]);
        self::assertStringContainsString('"before"', (string) $audit['payload']);
    }

    public function testEditValidatesAndRejectRemoves(): void
    {
        $id = $this->insertCamera('ACTIVE', 0.9, 1);

        $bad = $this->action($id, ['action' => 'edit', 'type' => 'SPEED_FIXED', 'speed_limit' => '73']);
        $good = $this->action($id, ['action' => 'edit', 'type' => 'RED_LIGHT', 'speed_limit' => '60',
            'heading' => '275']);
        $edited = $this->camera($id);
        $this->action($id, ['action' => 'reject']);

        self::assertSame([400, 303], [$bad->getStatusCode(), $good->getStatusCode()]);
        self::assertStringContainsString('text/html', $bad->getHeaderLine('Content-Type'));
        self::assertSame(
            ['RED_LIGHT', 60, 275],
            [$edited['type'], (int) $edited['speed_limit'], (int) $edited['heading']],
        );
        self::assertSame('REMOVED', $this->camera($id)['status']);
    }

    public function testMergeMovesVotesAndRemovesTheOtherPoint(): void
    {
        $keep = $this->insertCamera('ACTIVE', 0.8, 1);
        $other = $this->insertCamera('CANDIDATE', 0.95, 1, 41.30005);
        $this->pdo->prepare(
            'INSERT INTO votes (client_id, device_id, target_kind, target_id, value, weight, vote_day, created_at)'
            . " VALUES (UUID(), 'dev000000000000000000001', 'camera', ?, 1, 0.5, CURDATE(), NOW())",
        )->execute([$other]);

        $this->action($keep, ['action' => 'merge', 'other' => (string) $other]);

        self::assertSame(
            ['ACTIVE', '0.950', 'REMOVED', 1],
            [
                $this->camera($keep)['status'],
                $this->camera($keep)['confidence'],
                $this->camera($other)['status'],
                (int) Sql::query($this->pdo, "SELECT COUNT(*) FROM votes WHERE target_id = {$keep}")->fetchColumn(),
            ],
        );
    }

    public function testLockedObjectIsLeftAloneByScoreJob(): void
    {
        $locked = $this->insertCamera('ACTIVE', 0.9, 1);
        $this->action($locked, ['action' => 'lock']);
        $this->pdo->exec("UPDATE cameras SET confidence = 0.10 WHERE id = {$locked}");

        (new ScoreJob($this->pdo))->run($this->clock->now());

        self::assertSame(['ACTIVE', 4], [$this->camera($locked)['status'], (int) $this->camera($locked)['flags'] & 4]);
        $this->action($locked, ['action' => 'unlock']);
        (new ScoreJob($this->pdo))->run($this->clock->now());
        self::assertSame('REMOVED', $this->camera($locked)['status']);
    }

    public function testScoreJobRecordsActivationTime(): void
    {
        $id = $this->insertCamera('CANDIDATE', 0.75, 1);

        (new ScoreJob($this->pdo))->run($this->clock->now());

        self::assertSame('2026-12-05 12:00:00', $this->camera($id)['activated_at']);
    }

    public function testQueueAndDevices(): void
    {
        $passive = $this->insertCamera('CANDIDATE', 0.3, 1, flags: 8);
        $old = $this->insertCamera('CANDIDATE', 0.3, 1, 41.31);
        $this->pdo->exec("UPDATE cameras SET created_at = '2026-11-01 00:00:00' WHERE id = {$old}");
        $this->pdo->exec(
            'INSERT INTO devices (id, install_id, secret_enc, platform, created_at, last_seen_at)'
            . " VALUES ('dev000000000000000000002', 'i-2', 'x', 'android', NOW(), NOW())",
        );

        $queue = (new AdminQueries($this->pdo))->queue($this->clock->now());
        $block = ['id' => 'dev000000000000000000002', 'blocked' => '1'];
        [$token, $csrf] = $this->sessionWithCsrf();
        $refused = $this->request('POST', '/admin/devices', $block, $token)->getStatusCode();
        $this->request('POST', '/admin/devices', $block + ['_csrf' => $csrf], $token);

        self::assertSame(
            [[$passive], [$old], 403, 1, 1],
            [
                array_column($queue['passive'], 'id'),
                array_column($queue['waiting'], 'id'),
                $refused,
                (int) Sql::query($this->pdo, 'SELECT blocked FROM devices')->fetchColumn(),
                (int) Sql::query($this->pdo, "SELECT COUNT(*) FROM audit_log WHERE action = 'block'")->fetchColumn(),
            ],
        );
    }

    public function testLabFlagForLaserRecordings(): void
    {
        $this->pdo->exec(
            'INSERT INTO devices (id, install_id, secret_enc, platform, created_at, last_seen_at)'
            . " VALUES ('dev000000000000000000003', 'i-3', 'x', 'android', NOW(), NOW())",
        );
        [$token, $csrf] = $this->sessionWithCsrf();

        $form = ['id' => 'dev000000000000000000003', 'lab' => '1', '_csrf' => $csrf];
        $this->request('POST', '/admin/devices', $form, $token);

        self::assertSame(
            [1, 0, 'lab_on'],
            [
                (int) Sql::query($this->pdo, 'SELECT lab FROM devices')->fetchColumn(),
                (int) Sql::query($this->pdo, 'SELECT blocked FROM devices')->fetchColumn(),
                Sql::query($this->pdo, 'SELECT action FROM audit_log')->fetchColumn(),
            ],
        );
        $page = (string) $this->request('GET', '/admin/devices', null, $token)->getBody();
        self::assertStringContainsString('Sinov qurilmasi', $page);
    }

    public function testLogoutEndsTheSession(): void
    {
        [$token, $csrf] = $this->sessionWithCsrf();

        $this->request('POST', '/admin/logout', ['_csrf' => $csrf], $token);

        self::assertSame(302, $this->request('GET', '/admin', null, $token)->getStatusCode());
    }

    public function testResetChangesKeyAndEndsSessions(): void
    {
        $token = $this->session();

        $secret = (new AdminUsers($this->pdo))->reset('ali', 'another long password');

        self::assertNotSame($this->secret, $secret);
        self::assertSame(302, $this->request('GET', '/admin', null, $token)->getStatusCode());
    }

    /** @param array<string, string> $form */
    private function action(int $id, array $form): ResponseInterface
    {
        [$token, $csrf] = $this->sessionWithCsrf();

        return $this->request('POST', "/admin/camera?id={$id}", $form + ['_csrf' => $csrf], $token);
    }

    private function session(): string
    {
        return $this->sessionWithCsrf()[0];
    }

    /** @return array{string, string} */
    private function sessionWithCsrf(): array
    {
        $token = (new Sessions($this->pdo))->create(1, $this->clock->now());
        $admin = (new Sessions($this->pdo))->find($token, $this->clock->now());
        self::assertNotNull($admin);

        return [$token, $admin['csrf']];
    }

    private function login(string $login, string $password, string $code, string $ip = self::IP): ResponseInterface
    {
        $form = ['login' => $login, 'password' => $password, 'code' => $code];

        return $this->request('POST', '/admin/login', $form, null, $ip);
    }

    private function token(ResponseInterface $response): string
    {
        preg_match('/^ogoh_admin=([0-9a-f]{64})/', $response->getHeaderLine('Set-Cookie'), $match);

        return $match[1] ?? '';
    }

    /** @param array<string, string>|null $form */
    private function request(
        string $method,
        string $target,
        ?array $form = null,
        ?string $token = null,
        string $ip = self::IP,
    ): ResponseInterface {
        $request = (new ServerRequestFactory())
            ->createServerRequest($method, 'https://api.ogoh.uz' . $target, ['REMOTE_ADDR' => $ip]);
        parse_str((string) parse_url($target, PHP_URL_QUERY), $query);
        $request = $request->withQueryParams($query);
        if ($form !== null) {
            $request = $request->withHeader('Content-Type', 'application/x-www-form-urlencoded')
                ->withParsedBody($form);
        }
        if ($token !== null) {
            $request = $request->withCookieParams([Sessions::COOKIE => $token]);
        }

        return AppFactory::create($this->config, $this->pdo, $this->clock)->handle($request);
    }
}

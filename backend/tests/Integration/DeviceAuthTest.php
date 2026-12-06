<?php

declare(strict_types=1);

namespace Ogoh\Tests\Integration;

use Ogoh\Sql;
use Ogoh\AppFactory;
use Ogoh\Security\RequestSignature;
use Psr\Http\Message\ResponseInterface;
use Slim\Psr7\Factory\ServerRequestFactory;
use Slim\Psr7\Factory\StreamFactory;

final class DeviceAuthTest extends DatabaseTestCase
{
    private const INSTALL_ID = '3f2504e0-4f89-41d3-9a0c-0305e82c3301';

    /** @return array{device_id: string, device_secret: string, trust: float} */
    private function register(): array
    {
        $body = json_encode(['install_id' => self::INSTALL_ID, 'platform' => 'android', 'os' => 29,
            'model' => 'MTK8227L', 'app_version' => '0.0.1', 'head_unit' => true]);
        $request = (new ServerRequestFactory())->createServerRequest('POST', '/v1/devices/register')
            ->withHeader('Content-Type', 'application/json')
            ->withBody((new StreamFactory())->createStream((string) $body));
        $response = $this->app()->handle($request);
        self::assertSame(200, $response->getStatusCode(), (string) $response->getBody());
        /** @var array{device_id: string, device_secret: string, trust: float} $data */
        $data = json_decode((string) $response->getBody(), true, 512, JSON_THROW_ON_ERROR);

        return $data;
    }

    /** @return \Slim\App<\DI\Container> */
    private function app(): \Slim\App
    {
        return AppFactory::create($this->config, $this->pdo, $this->clock);
    }

    private function signedGet(string $target, string $deviceId, string $secret, ?int $ts = null): ResponseInterface
    {
        $ts ??= $this->clock->now()->getTimestamp();
        $request = (new ServerRequestFactory())->createServerRequest('GET', 'https://api.ogoh.uz' . $target)
            ->withHeader('X-Device-Id', $deviceId)
            ->withHeader('X-Timestamp', (string) $ts)
            ->withHeader('X-Signature', RequestSignature::sign($secret, 'GET', $target, $ts, ''));

        return $this->app()->handle($request);
    }

    public function testRegisterGivesIdAndSecret(): void
    {
        $device = $this->register();
        self::assertMatchesRegularExpression('/^d_[a-z2-7]{22}$/', $device['device_id']);
        self::assertSame(32, strlen((string) base64_decode($device['device_secret'], true)));
        self::assertSame(0.5, $device['trust']);
        $stored = Sql::query($this->pdo, 'SELECT secret_enc FROM devices')->fetchColumn();
        self::assertIsString($stored);
        self::assertStringNotContainsString((string) base64_decode($device['device_secret']), $stored);
    }

    public function testSignedRequestPassesAndBadSignatureIs401(): void
    {
        $device = $this->register();
        $secret = (string) base64_decode($device['device_secret']);

        $ok = $this->signedGet('/v1/cameras/delta?since=0', $device['device_id'], $secret);
        self::assertSame(200, $ok->getStatusCode(), (string) $ok->getBody());
        self::assertNotSame('', $ok->getHeaderLine('Date'));

        $wrong = $this->signedGet('/v1/cameras/delta?since=0', $device['device_id'], random_bytes(32));
        self::assertSame(401, $wrong->getStatusCode());
        self::assertStringContainsString('"unauthorized"', (string) $wrong->getBody());

        $unknown = $this->signedGet('/v1/cameras/delta?since=0', 'd_unknownunknownunknown', $secret);
        self::assertSame(401, $unknown->getStatusCode());

        $unsigned = $this->app()->handle(
            (new ServerRequestFactory())->createServerRequest('GET', '/v1/cameras/snapshot'),
        );
        self::assertSame(401, $unsigned->getStatusCode());
    }

    public function testTamperedQueryIs401(): void
    {
        $device = $this->register();
        $secret = (string) base64_decode($device['device_secret']);
        $ts = $this->clock->now()->getTimestamp();
        $request = (new ServerRequestFactory())->createServerRequest('GET', '/v1/cameras/delta?since=5')
            ->withHeader('X-Device-Id', $device['device_id'])
            ->withHeader('X-Timestamp', (string) $ts)
            ->withHeader('X-Signature', RequestSignature::sign($secret, 'GET', '/v1/cameras/delta?since=0', $ts, ''));
        self::assertSame(401, $this->app()->handle($request)->getStatusCode());
    }

    public function testClockSkewIs401WithItsOwnCode(): void
    {
        $device = $this->register();
        $secret = (string) base64_decode($device['device_secret']);
        $late = $this->signedGet(
            '/v1/cameras/delta?since=0',
            $device['device_id'],
            $secret,
            $this->clock->now()->getTimestamp() - 301,
        );
        self::assertSame(401, $late->getStatusCode());
        self::assertStringContainsString('"clock_skew"', (string) $late->getBody());
    }

    public function testReRegisterRotatesTheSecretAndBlockedDevicesAreRejected(): void
    {
        $first = $this->register();
        $second = $this->register();
        self::assertSame($first['device_id'], $second['device_id']);
        self::assertNotSame($first['device_secret'], $second['device_secret']);
        $oldSecret = (string) base64_decode($first['device_secret']);
        $old = $this->signedGet('/v1/cameras/delta?since=0', $first['device_id'], $oldSecret);
        self::assertSame(401, $old->getStatusCode());

        $this->pdo->exec('UPDATE devices SET blocked = 1');
        $newSecret = (string) base64_decode($second['device_secret']);
        $blocked = $this->signedGet('/v1/cameras/delta?since=0', $second['device_id'], $newSecret);
        self::assertSame(401, $blocked->getStatusCode());
    }

    public function testInvalidRegisterBodyIs400(): void
    {
        $request = (new ServerRequestFactory())->createServerRequest('POST', '/v1/devices/register')
            ->withHeader('Content-Type', 'application/json')
            ->withBody((new StreamFactory())->createStream('{"install_id":"nope","platform":"android"}'));
        $response = $this->app()->handle($request);
        self::assertSame(400, $response->getStatusCode());
        self::assertStringContainsString('"bad_request"', (string) $response->getBody());
    }

    public function testSnapshotEtagAndGzip(): void
    {
        $device = $this->register();
        $secret = (string) base64_decode($device['device_secret']);
        $this->insertCamera('ACTIVE', 0.9, 1);
        $this->setVersion(1);

        $ts = $this->clock->now()->getTimestamp();
        $base = (new ServerRequestFactory())->createServerRequest('GET', '/v1/cameras/snapshot')
            ->withHeader('X-Device-Id', $device['device_id'])
            ->withHeader('X-Timestamp', (string) $ts)
            ->withHeader('X-Signature', RequestSignature::sign($secret, 'GET', '/v1/cameras/snapshot', $ts, ''));

        $gzip = $this->app()->handle($base->withHeader('Accept-Encoding', 'gzip'));
        self::assertSame(200, $gzip->getStatusCode());
        self::assertSame('gzip', $gzip->getHeaderLine('Content-Encoding'));
        self::assertSame('"UZ-v1"', $gzip->getHeaderLine('ETag'));
        $data = json_decode((string) gzdecode((string) $gzip->getBody()), true);
        self::assertIsArray($data);
        self::assertSame(1, $data['version']);
        self::assertSame([[1, 'SPEED_FIXED', 41.3, 69.2, 90, 70, 0.9, 'A', 0]], $data['cameras']);

        $plain = $this->app()->handle($base);
        self::assertSame('', $plain->getHeaderLine('Content-Encoding'));
        self::assertSame($data, json_decode((string) $plain->getBody(), true));

        $notModified = $this->app()->handle($base->withHeader('If-None-Match', '"UZ-v1"'));
        self::assertSame(304, $notModified->getStatusCode());
        self::assertSame('', (string) $notModified->getBody());
    }
}

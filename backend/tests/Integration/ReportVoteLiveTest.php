<?php

declare(strict_types=1);

namespace Ogoh\Tests\Integration;

use DateInterval;
use Ogoh\AppFactory;
use Ogoh\Job\LiveExpireJob;
use Ogoh\Job\ScoreJob;
use Ogoh\Security\RequestSignature;
use Ogoh\Sql;
use Psr\Http\Message\ResponseInterface;
use Slim\Psr7\Factory\ServerRequestFactory;
use Slim\Psr7\Factory\StreamFactory;

/** Phase 6: reports, votes, live layer, trust and rate limits (docs/02 §4, §6, 04 §3.4–3.6). */
final class ReportVoteLiveTest extends DatabaseTestCase
{
    private const LAT = 41.311;
    private const LNG = 69.279;

    /** @var array<string, string> device id => secret */
    private array $secrets = [];
    private int $installs = 0;

    private function device(): string
    {
        $this->installs++;
        $installId = sprintf('3f2504e0-4f89-41d3-9a0c-%012d', $this->installs);
        $body = (string) json_encode(['install_id' => $installId, 'platform' => 'android']);
        $request = (new ServerRequestFactory())->createServerRequest('POST', '/v1/devices/register')
            ->withHeader('Content-Type', 'application/json')
            ->withBody((new StreamFactory())->createStream($body));
        $data = $this->json(AppFactory::create($this->config, $this->pdo, $this->clock)->handle($request));
        $this->secrets[(string) $data['device_id']] = base64_decode((string) $data['device_secret'], true) ?: '';

        return (string) $data['device_id'];
    }

    /** @param array<string, mixed>|null $body */
    private function send(string $device, string $method, string $target, ?array $body = null): ResponseInterface
    {
        $json = $body === null ? '' : (string) json_encode($body);
        $ts = $this->clock->now()->getTimestamp();
        $request = (new ServerRequestFactory())->createServerRequest($method, 'https://api.ogoh.uz' . $target)
            ->withHeader('X-Device-Id', $device)
            ->withHeader('X-Timestamp', (string) $ts)
            ->withHeader('X-Signature', RequestSignature::sign($this->secrets[$device], $method, $target, $ts, $json));
        if ($body !== null) {
            $request = $request->withHeader('Content-Type', 'application/json')
                ->withBody((new StreamFactory())->createStream($json));
        }

        return AppFactory::create($this->config, $this->pdo, $this->clock)->handle($request);
    }

    /** @return array<string, mixed> */
    private function json(ResponseInterface $response, int $status = 200): array
    {
        self::assertSame($status, $response->getStatusCode(), (string) $response->getBody());
        /** @var array<string, mixed> $data */
        $data = json_decode((string) $response->getBody(), true, 512, JSON_THROW_ON_ERROR);

        return $data;
    }

    /** @return array<string, mixed> */
    private function report(string $device, string $type, float $dLat = 0.0, ?string $clientId = null): array
    {
        return $this->json($this->send($device, 'POST', '/v1/reports', [
            'client_id' => $clientId ?? $this->uuid(), 'type' => $type, 'lat' => self::LAT + $dLat,
            'lng' => self::LNG, 'heading' => 90, 'speed_kmh' => 60, 'accuracy' => 5,
            'ts' => $this->clock->now()->getTimestamp(), 'source' => 'button',
        ]));
    }

    private function vote(string $device, int $id, int $value, string $kind = 'camera', float $dLat = 0.0): string
    {
        $data = $this->json($this->send($device, 'POST', '/v1/votes', [
            'client_id' => $this->uuid(), 'kind' => $kind, 'object_id' => $id, 'value' => $value,
            'ts' => $this->clock->now()->getTimestamp(), 'lat' => self::LAT + $dLat, 'lng' => self::LNG,
        ]));

        return (string) $data['status'];
    }

    /** @return array<string, mixed> */
    private function live(string $device): array
    {
        return $this->json($this->send($device, 'GET', '/v1/live?lat=' . self::LAT . '&lng=' . self::LNG . '&r=30'));
    }

    private function later(int $seconds): void
    {
        $this->clock->time = $this->clock->time->add(new DateInterval("PT{$seconds}S"));
    }

    private function uuid(): string
    {
        $hex = bin2hex(random_bytes(16));

        return sprintf(
            '%s-%s-4%s-a%s-%s',
            substr($hex, 0, 8),
            substr($hex, 8, 4),
            substr($hex, 13, 3),
            substr($hex, 17, 3),
            substr($hex, 20, 12),
        );
    }

    private function trust(string $device): float
    {
        $read = $this->pdo->prepare('SELECT trust FROM devices WHERE id = ?');
        $read->execute([$device]);

        return (float) $read->fetchColumn();
    }

    public function testThreeYesVotesActivateAReportedCandidate(): void
    {
        $reporter = $this->device();
        $created = $this->report($reporter, 'SPEED_FIXED');
        self::assertSame('created', $created['status']);
        $id = (int) $created['object_id'];
        self::assertSame('CANDIDATE', $this->camera($id)['status']);
        self::assertEqualsWithDelta(0.15, (float) $this->camera($id)['confidence'], 0.0001);

        $voters = [$this->device(), $this->device(), $this->device()];
        self::assertSame('applied', $this->vote($voters[0], $id, 1));
        self::assertSame('applied', $this->vote($voters[1], $id, 1));
        (new ScoreJob($this->pdo))->run($this->clock->now());
        self::assertSame('CANDIDATE', $this->camera($id)['status'], 'two drivers are not enough');

        self::assertSame('applied', $this->vote($voters[2], $id, 1));
        (new ScoreJob($this->pdo))->run($this->clock->now());
        self::assertSame('ACTIVE', $this->camera($id)['status']);
        self::assertEqualsWithDelta(0.55, $this->trust($reporter), 0.0001, 'reporter rewarded');
    }

    public function testCandidatesAreOfferedForVerificationAndVotesAreChecked(): void
    {
        $a = $this->device();
        $b = $this->device();
        $id = (int) $this->report($a, 'RED_LIGHT')['object_id'];
        $live = $this->live($b);
        self::assertSame([[$id, 'RED_LIGHT', self::LAT, self::LNG, 90]], $live['candidates']);

        self::assertSame('ignored', $this->vote($b, $id, -1, 'camera', 0.01), 'more than 300 m away');
        self::assertSame('applied', $this->vote($b, $id, -1));
        self::assertSame('duplicate', $this->vote($b, $id, 1), 'one vote a day');
        self::assertEqualsWithDelta(0.05, (float) $this->camera($id)['confidence'], 0.0001);

        (new ScoreJob($this->pdo))->run($this->clock->now());
        self::assertSame('REJECTED', $this->camera($id)['status']);
        self::assertEqualsWithDelta(0.40, $this->trust($a), 0.0001, 'reporter penalised');
    }

    public function testMobileRadarReachesOtherDevicesAndExpires(): void
    {
        [$a, $b, $c] = [$this->device(), $this->device(), $this->device()];
        $first = $this->report($a, 'MOBILE_RADAR');
        self::assertSame('created', $first['status']);
        $events = $this->live($b)['events'];
        self::assertIsArray($events);
        self::assertCount(1, $events);
        $expected = [$first['object_id'], 'MOBILE_RADAR', self::LAT, self::LNG, 90, 1];
        self::assertSame($expected, array_slice($events[0], 0, 6));
        $start = $this->clock->now()->getTimestamp();
        self::assertSame($start + 3 * 3600, $events[0][6]);

        // 100 m further on: the same radar, one more confirmation and +2 h.
        $second = $this->report($c, 'MOBILE_RADAR', 0.0009);
        self::assertSame(['status' => 'merged', 'object_id' => $first['object_id']], $second);
        $this->later(31);
        $events = $this->live($b)['events'];
        self::assertIsArray($events);
        self::assertSame(2, $events[0][5]);
        self::assertSame($start + 5 * 3600, $events[0][6]);

        $this->later(5 * 3600);
        self::assertSame(1, (new LiveExpireJob($this->pdo))->run($this->clock->now()));
        self::assertSame([], $this->live($b)['events']);
    }

    public function testTwoNoVotesRemoveALiveEventAndLowTrustDoesNotCreateOne(): void
    {
        [$a, $b, $c] = [$this->device(), $this->device(), $this->device()];
        $id = (int) $this->report($a, 'POLICE_POST')['object_id'];
        self::assertSame('applied', $this->vote($b, $id, -1, 'live'));
        self::assertCount(1, (array) $this->live($b)['events']);
        self::assertSame('applied', $this->vote($c, $id, -1, 'live'));
        $this->later(31);
        self::assertSame([], $this->live($b)['events']);

        $this->pdo->prepare('UPDATE devices SET trust = 0.3 WHERE id = ?')->execute([$c]);
        $this->later(3600);
        self::assertSame(['status' => 'ignored', 'object_id' => null], $this->report($c, 'MOBILE_RADAR', 0.05));
    }

    public function testReportsAreIdempotentAndRateLimited(): void
    {
        $a = $this->device();
        $clientId = $this->uuid();
        $first = $this->report($a, 'SPEED_FIXED', 0.0, $clientId);
        $this->later(25);
        self::assertSame($first, $this->report($a, 'SPEED_FIXED', 0.0, $clientId));
        self::assertSame(1, (int) Sql::query($this->pdo, 'SELECT COUNT(*) FROM reports')->fetchColumn());

        $this->later(25);
        $this->report($a, 'LANE', 0.02);
        $refused = $this->send($a, 'POST', '/v1/reports', [
            'client_id' => $this->uuid(), 'type' => 'LANE', 'lat' => self::LAT + 0.04, 'lng' => self::LNG,
            'ts' => $this->clock->now()->getTimestamp(),
        ]);
        self::assertSame(429, $refused->getStatusCode());
        self::assertSame('rate_limited', $this->json($refused, 429)['error']['code'] ?? null);
        self::assertGreaterThan(0, (int) $refused->getHeaderLine('Retry-After'));

        $this->json($this->send($a, 'GET', '/v1/live?lat=41.3&lng=69.2&r=30'));
        self::assertSame(429, $this->send($a, 'GET', '/v1/live?lat=41.3&lng=69.2&r=30')->getStatusCode());
    }

    public function testBadBodiesAre400(): void
    {
        $a = $this->device();
        $body = ['client_id' => 'x', 'type' => 'SPEED_FIXED', 'lat' => 1, 'lng' => 1];
        $bad = $this->send($a, 'POST', '/v1/reports', $body);
        self::assertSame(400, $bad->getStatusCode());
        $bad = $this->send($a, 'POST', '/v1/votes', ['client_id' => $this->uuid(), 'object_id' => 1, 'value' => 2]);
        self::assertSame(400, $bad->getStatusCode());
        self::assertSame(400, $this->send($a, 'GET', '/v1/live?lat=abc&lng=1')->getStatusCode());
    }
}

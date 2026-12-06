<?php

declare(strict_types=1);

namespace Ogoh\Tests\Integration;

use Ogoh\Geo\Geo;
use Ogoh\Job\ClusterJob;
use Ogoh\Passive\SynthBrakes;
use Ogoh\Passive\SynthLoader;
use Ogoh\Sql;

/** Phase 7: telemetry endpoints and the `cluster` job on synthetic data (docs/02 §5, 04 §3.7). */
final class PassiveIntegrationTest extends DatabaseTestCase
{
    use SignedClient;

    /** @return array<string, mixed> */
    private function brake(int $vmin = 60): array
    {
        return [
            'lat' => 39.654, 'lng' => 66.959, 'heading' => 90, 'v0' => 80, 'vmin' => $vmin, 'v1' => 75,
            'acc' => 5, 'hour' => $this->clock->now()->getTimestamp() - 7200,
        ];
    }

    private function rows(string $table): int
    {
        return (int) Sql::query($this->pdo, "SELECT COUNT(*) FROM {$table}")->fetchColumn();
    }

    private function accepted(\Psr\Http\Message\ResponseInterface $response): int
    {
        $accepted = $this->json($response)['accepted'] ?? null;

        return is_int($accepted) ? $accepted : -1;
    }

    private function geojsonPath(): string
    {
        return $this->snapshotDir . '-candidates.geojson';
    }

    protected function tearDown(): void
    {
        if (isset($this->snapshotDir) && is_file($this->geojsonPath())) {
            unlink($this->geojsonPath());
        }
        parent::tearDown();
    }

    public function testBrakeAndPassBatchesAreValidatedAndIdempotent(): void
    {
        $device = $this->device();
        $batch = ['client_id' => $this->uuid(), 'events' => [$this->brake(), $this->brake(62), $this->brake(75)]];

        $first = $this->accepted($this->send($device, 'POST', '/v1/telemetry/brake', $batch));
        $retry = $this->accepted($this->send($device, 'POST', '/v1/telemetry/brake', $batch));
        self::assertSame([2, 2], [$first, $retry]);
        self::assertSame(2, $this->rows('brake_events'), 'a retried batch is not stored twice');

        $passes = ['client_id' => $this->uuid(), 'day' => '2026-12-05', 'cells' => ['tq2x8kd:4' => 3, 'bad' => 1]];
        self::assertSame(1, $this->accepted($this->send($device, 'POST', '/v1/telemetry/passes', $passes)));
        $this->send($device, 'POST', '/v1/telemetry/passes', $passes);
        $other = ['client_id' => $this->uuid(), 'day' => '2026-12-05', 'cells' => ['tq2x8kd:4' => 2]];
        $this->json($this->send($this->device(), 'POST', '/v1/telemetry/passes', $other));
        $row = Sql::query($this->pdo, 'SELECT passes, devices FROM pass_counts')->fetch();
        self::assertSame(['passes' => 5, 'devices' => 2], array_map('intval', (array) $row));

        $noId = $this->send($device, 'POST', '/v1/telemetry/brake', ['events' => [$this->brake()]]);
        self::assertSame(400, $noId->getStatusCode());
        $tooOld = ['client_id' => $this->uuid(), 'day' => '2026-11-01', 'cells' => ['tq2x8kd:4' => 1]];
        self::assertSame(0, $this->accepted($this->send($device, 'POST', '/v1/telemetry/passes', $tooOld)));
    }

    public function testTelemetryIsLimitedToTenRequestsAnHour(): void
    {
        $device = $this->device();
        for ($i = 0; $i < 10; $i++) {
            $batch = ['client_id' => $this->uuid(), 'events' => [$this->brake()]];
            $this->json($this->send($device, 'POST', '/v1/telemetry/brake', $batch));
        }
        $batch = ['client_id' => $this->uuid(), 'events' => [$this->brake()]];
        $refused = $this->send($device, 'POST', '/v1/telemetry/brake', $batch);

        self::assertSame(429, $refused->getStatusCode());
        self::assertNotSame('', $refused->getHeaderLine('Retry-After'));
    }

    public function testClusterFindsTheSyntheticCameraAndNothingElse(): void
    {
        $synth = (new SynthLoader($this->pdo))->load($this->clock->now());
        $job = new ClusterJob($this->pdo, $this->geojsonPath());

        $first = $job->run($this->clock->now());
        $second = $job->run($this->clock->now());

        self::assertSame(1, $first['candidates']);
        self::assertSame(1, $first['created']);
        self::assertSame(['clusters' => $first['clusters'], 'candidates' => 1, 'created' => 0], $second);
        /**
         * @var list<array{type: string, lat: string, lng: string, confidence: string, status: string,
         *     flags: int|string, limit_guess: int|string|null}> $cameras
         */
        $cameras = Sql::query($this->pdo, 'SELECT * FROM cameras')->fetchAll();
        self::assertCount(1, $cameras);
        $camera = $cameras[0];
        self::assertSame(['SPEED_FIXED', 'CANDIDATE', 8, 60], [
            $camera['type'], $camera['status'], (int) $camera['flags'], (int) $camera['limit_guess'],
        ]);
        self::assertSame('0.450', $camera['confidence'], 'passive evidence alone stays below ACTIVE');
        $lat = (float) $camera['lat'];
        $lng = (float) $camera['lng'];
        self::assertLessThan(20.0, Geo::distanceM($synth->camera['lat'], $synth->camera['lng'], $lat, $lng));

        /** @var array{features: list<array{properties: array{devices: int}}>} $geojson */
        $geojson = json_decode((string) file_get_contents($this->geojsonPath()), true, 512, JSON_THROW_ON_ERROR);
        self::assertCount(1, $geojson['features']);
        self::assertSame(12, $geojson['features'][0]['properties']['devices']);
    }

    public function testClusterNudgesAnExistingCandidateOnceADay(): void
    {
        (new SynthLoader($this->pdo))->load($this->clock->now());
        $point = SynthBrakes::along(5);
        $this->pdo->prepare(
            'INSERT INTO cameras (type, lat, lng, cell, heading, confidence, status, flags, version, created_at,'
            . " updated_at) VALUES ('SPEED_FIXED', ?, ?, ?, 90, 0.150, 'CANDIDATE', 0, 1, NOW(), NOW())",
        )->execute([$point['lat'], $point['lng'], Geo::cell($point['lat'], $point['lng'])]);
        $job = new ClusterJob($this->pdo, $this->geojsonPath());

        $job->run($this->clock->now());
        $job->run($this->clock->now());

        self::assertSame(1, $this->rows('cameras'), 'no second camera next to the reported one');
        self::assertSame('0.180', Sql::query($this->pdo, 'SELECT confidence FROM cameras')->fetchColumn());
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Tests\Integration;

use Ogoh\Sql;

/** Phase 9: laser learning-mode uploads (docs/08-laser-module.md §3.5, 04 §3.7). */
final class LaserRawTest extends DatabaseTestCase
{
    use SignedClient;

    private const CLIENT_ID = '7d1f7a4e-2c4b-4f0e-9a51-0b8d7f3c2e10';

    public function testOnlyLabDevicesMayUpload(): void
    {
        $device = $this->device();

        $refused = $this->send($device, 'POST', '/v1/telemetry/laser-raw', $this->batch());

        self::assertSame(403, $refused->getStatusCode());
        self::assertStringContainsString('not_lab_device', (string) $refused->getBody());
        self::assertSame(0, (int) Sql::query($this->pdo, 'SELECT COUNT(*) FROM laser_raw')->fetchColumn());
    }

    public function testLabUploadIsValidatedAndIdempotent(): void
    {
        $device = $this->device();
        $this->pdo->prepare('UPDATE devices SET lab = 1 WHERE id = ?')->execute([$device]);

        $first = $this->json($this->send($device, 'POST', '/v1/telemetry/laser-raw', $this->batch()));
        $retry = $this->json($this->send($device, 'POST', '/v1/telemetry/laser-raw', $this->batch()));
        $bad = $this->send($device, 'POST', '/v1/telemetry/laser-raw', ['client_id' => self::CLIENT_ID]);

        self::assertSame([1, 1, 400], [$first['accepted'], $retry['accepted'], $bad->getStatusCode()]);
        $row = Sql::query($this->pdo, 'SELECT sensor, pulses, ipi_us FROM laser_raw')->fetch();
        self::assertIsArray($row);
        self::assertSame([1, 6, [1000, 1001, 999, 1000, 1002]], [
            (int) $row['sensor'],
            (int) $row['pulses'],
            json_decode((string) $row['ipi_us'], true),
        ]);
    }

    /** @return array<string, mixed> */
    private function batch(): array
    {
        $t = $this->clock->now()->getTimestamp() - 60;

        return [
            'client_id' => self::CLIENT_ID,
            'packets' => [
                ['t' => $t, 'sensor' => 1, 'ipi_us' => [1000, 1001, 999, 1000, 1002]],
                ['t' => $t, 'sensor' => 0, 'ipi_us' => [1000, 1001, 999]],
                ['t' => $t, 'sensor' => 0, 'ipi_us' => [1000, 0, 999, 1000]],
            ],
        ];
    }
}

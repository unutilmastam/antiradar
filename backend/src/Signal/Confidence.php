<?php

declare(strict_types=1);

namespace Ogoh\Signal;

use DateTimeImmutable;
use Ogoh\Camera\Versions;
use PDO;

/**
 * Confidence signals and device trust (docs/02-data-pipeline.md §6). Callers hold a transaction:
 * the change, its log row and the new version are committed together.
 */
final class Confidence
{
    public const REPORT_WEIGHT = 0.20;
    public const NEW_CANDIDATE_WEIGHT = 0.30;
    public const YES_WEIGHT = 0.40;
    public const NO_WEIGHT = -0.20;
    public const TRUST_REPORT_ACTIVE = 0.05;
    public const TRUST_REPORT_REJECTED = -0.10;
    public const TRUST_SPAM = 0.1;
    public const TRUST_MIN = 0.1;
    public const TRUST_MAX = 1.0;
    public const LIVE_MIN_TRUST = 0.4;

    public function __construct(private readonly PDO $pdo)
    {
    }

    /** Adds $delta to a camera's confidence (clamped to 0..1) and logs it. */
    public function apply(int $cameraId, float $delta, string $reason, ?int $refId, DateTimeImmutable $now): void
    {
        $time = $now->format('Y-m-d H:i:s');
        $version = Versions::next($this->pdo);
        $this->pdo->prepare(
            'UPDATE cameras SET confidence = LEAST(1, GREATEST(0, confidence + ?)), version = ?, updated_at = ?,'
            . ' last_positive_at = IF(? > 0, ?, last_positive_at) WHERE id = ?',
        )->execute([round($delta, 3), $version, $time, $delta, $time, $cameraId]);
        $this->pdo->prepare(
            'INSERT INTO confidence_log (camera_id, delta, reason, ref_id, created_at) VALUES (?, ?, ?, ?, ?)',
        )->execute([$cameraId, round($delta, 3), $reason, $refId, $time]);
    }

    public function trust(string $deviceId): float
    {
        $read = $this->pdo->prepare('SELECT trust FROM devices WHERE id = ?');
        $read->execute([$deviceId]);
        $value = $read->fetchColumn();

        return $value === false ? self::TRUST_MIN : (float) $value;
    }

    public function adjustTrust(string $deviceId, float $delta): void
    {
        $this->pdo->prepare('UPDATE devices SET trust = LEAST(?, GREATEST(?, trust + ?)) WHERE id = ?')
            ->execute([self::TRUST_MAX, self::TRUST_MIN, $delta, $deviceId]);
    }

    /** More than 20 reports a day (02 §6.1): trust drops to 0.1 until it is earned back. */
    public function markSpam(string $deviceId): void
    {
        $this->pdo->prepare('UPDATE devices SET trust = ? WHERE id = ?')->execute([self::TRUST_SPAM, $deviceId]);
    }
}

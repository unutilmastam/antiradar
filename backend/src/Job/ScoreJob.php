<?php

declare(strict_types=1);

namespace Ogoh\Job;

use DateTimeImmutable;
use Ogoh\Camera\Versions;
use Ogoh\Signal\Confidence;
use PDO;
use Throwable;

/**
 * Status transitions by confidence (docs/02-data-pipeline.md §2). Locked objects (flag 4) never
 * change automatically. Reports and votes change confidence when they arrive; here the devices
 * that reported a candidate are rewarded when it becomes ACTIVE and penalised when it is
 * REJECTED (02 §6.1).
 */
final class ScoreJob
{
    public const ACTIVATE_AT = 0.70;
    public const STALE_BELOW = 0.35;
    public const DROP_BELOW = 0.15;

    /** [from, to, condition] in order: an ACTIVE object at 0.10 goes STALE and then REMOVED in one run. */
    private const TRANSITIONS = [
        ['CANDIDATE', 'ACTIVE', 'confidence >= ' . self::ACTIVATE_AT],
        ['STALE', 'ACTIVE', 'confidence >= ' . self::ACTIVATE_AT],
        ['CANDIDATE', 'REJECTED', 'confidence < ' . self::DROP_BELOW],
        ['ACTIVE', 'STALE', 'confidence < ' . self::STALE_BELOW],
        ['STALE', 'REMOVED', 'confidence < ' . self::DROP_BELOW],
    ];

    public function __construct(private readonly PDO $pdo)
    {
    }

    /** @return int number of status changes */
    public function run(DateTimeImmutable $now): int
    {
        $this->pdo->beginTransaction();
        try {
            $version = Versions::next($this->pdo);
            $changed = 0;
            foreach (self::TRANSITIONS as [$from, $to, $condition]) {
                if ($from === 'CANDIDATE') {
                    $this->rewardReporters($condition, $to === 'ACTIVE'
                        ? Confidence::TRUST_REPORT_ACTIVE
                        : Confidence::TRUST_REPORT_REJECTED);
                }
                // activated_at: CANDIDATE → ACTIVE time for the admin statistics (02 §9).
                $activates = $from === 'CANDIDATE' && $to === 'ACTIVE';
                $activated = $activates ? ', activated_at = COALESCE(activated_at, ?)' : '';
                $update = $this->pdo->prepare(
                    "UPDATE cameras SET status = ?, version = ?, updated_at = ?{$activated}"
                    . " WHERE status = ? AND flags & 4 = 0 AND {$condition}",
                );
                $time = $now->format('Y-m-d H:i:s');
                $update->execute($activates ? [$to, $version, $time, $time, $from] : [$to, $version, $time, $from]);
                $changed += $update->rowCount();
            }
            $changed > 0 ? $this->pdo->commit() : $this->pdo->rollBack();
        } catch (Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }

        return $changed;
    }

    /** Devices whose report created or confirmed a candidate that is about to change status. */
    private function rewardReporters(string $condition, float $delta): void
    {
        $find = $this->pdo->query(
            "SELECT DISTINCT r.device_id FROM reports r JOIN cameras c ON c.id = r.target_id"
            . " WHERE r.target_kind = 'camera' AND c.status = 'CANDIDATE' AND c.flags & 4 = 0"
            . " AND c.{$condition}",
        );
        $confidence = new Confidence($this->pdo);
        foreach ($find === false ? [] : $find->fetchAll(PDO::FETCH_COLUMN) as $deviceId) {
            $confidence->adjustTrust((string) $deviceId, $delta);
        }
    }
}

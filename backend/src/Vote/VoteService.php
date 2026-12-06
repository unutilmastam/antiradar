<?php

declare(strict_types=1);

namespace Ogoh\Vote;

use DateTimeImmutable;
use Ogoh\Geo\Geo;
use Ogoh\Report\ReportService;
use Ogoh\Signal\Confidence;
use PDO;
use PDOException;
use Throwable;

/**
 * "Bu yerda kamera bormidi?" answers (docs/02-data-pipeline.md §6.2, §4.3). One vote per device,
 * object and day; the device must have been within 300 m of the object.
 */
final class VoteService
{
    public const MAX_DISTANCE_M = 300.0;
    public const LIVE_DENIALS_TO_REMOVE = 2;
    private const DUPLICATE_KEY = '23000';

    private readonly Confidence $confidence;

    public function __construct(private readonly PDO $pdo)
    {
        $this->confidence = new Confidence($pdo);
    }

    /** @return string applied | duplicate | ignored */
    public function submit(string $deviceId, VoteRequest $vote, DateTimeImmutable $now): string
    {
        $this->pdo->beginTransaction();
        try {
            $status = $this->apply($deviceId, $vote, $now);
            $status === 'applied' ? $this->pdo->commit() : $this->pdo->rollBack();
        } catch (PDOException $e) {
            $this->pdo->rollBack();
            if ((string) $e->getCode() === self::DUPLICATE_KEY) {
                return 'duplicate';
            }
            throw $e;
        } catch (Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }

        return $status;
    }

    private function apply(string $deviceId, VoteRequest $vote, DateTimeImmutable $now): string
    {
        $object = $this->object($vote, $now);
        if ($object === null) {
            return 'ignored';
        }
        $distance = Geo::distanceM($vote->lat, $vote->lng, (float) $object['lat'], (float) $object['lng']);
        if ($distance > self::MAX_DISTANCE_M) {
            return 'ignored';
        }
        $trust = $this->confidence->trust($deviceId);
        // The unique key (device, target, day) rejects a second vote before anything changes.
        $this->pdo->prepare(
            'INSERT INTO votes (client_id, device_id, target_kind, target_id, value, weight, applied, vote_day,'
            . ' created_at) VALUES (?, ?, ?, ?, ?, ?, 1, ?, ?)',
        )->execute([
            $vote->clientId, $deviceId, $vote->kind, $vote->objectId, $vote->value, $trust,
            $now->format('Y-m-d'), $now->format('Y-m-d H:i:s'),
        ]);
        $voteId = (int) $this->pdo->lastInsertId();
        if ($vote->kind === 'camera') {
            $weight = $vote->value > 0 ? Confidence::YES_WEIGHT : Confidence::NO_WEIGHT;
            $reason = $vote->value > 0 ? 'vote_yes' : 'vote_no';
            $this->confidence->apply($vote->objectId, $weight * $trust, $reason, $voteId, $now);
        } elseif ($vote->value > 0) {
            ReportService::confirmLive($this->pdo, $object, $now);
        } else {
            $this->denyLive($object, $now);
        }

        return 'applied';
    }

    /** @param array<string, mixed> $event */
    private function denyLive(array $event, DateTimeImmutable $now): void
    {
        // Two "Yo'q" remove a live event at once (02 §4.3).
        $remove = (int) $event['denials'] + 1 >= self::LIVE_DENIALS_TO_REMOVE;
        $this->pdo->prepare(
            'UPDATE live_events SET denials = denials + 1, expires_at = IF(?, ?, expires_at) WHERE id = ?',
        )->execute([$remove ? 1 : 0, $now->format('Y-m-d H:i:s'), (int) $event['id']]);
    }

    /** @return array<string, mixed>|null */
    private function object(VoteRequest $vote, DateTimeImmutable $now): ?array
    {
        if ($vote->kind === 'camera') {
            $find = $this->pdo->prepare(
                "SELECT * FROM cameras WHERE id = ? AND status IN ('CANDIDATE', 'ACTIVE', 'STALE')",
            );
            $find->execute([$vote->objectId]);
        } else {
            $find = $this->pdo->prepare('SELECT * FROM live_events WHERE id = ? AND expires_at > ?');
            $find->execute([$vote->objectId, $now->format('Y-m-d H:i:s')]);
        }
        $row = $find->fetch();

        return is_array($row) ? $row : null;
    }
}

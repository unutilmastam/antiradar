<?php

declare(strict_types=1);

namespace Ogoh\Admin;

use DateTimeImmutable;
use InvalidArgumentException;
use Ogoh\Camera\Versions;
use PDO;
use Throwable;

/**
 * Admin changes to cameras (docs/04-backend-api.md §5). Each one runs in a transaction, moves the
 * global version (so apps receive it in the next delta), logs a confidence change as `admin`
 * and writes audit_log with the values before and after.
 */
final class CameraAdmin
{
    public const TYPES = ['SPEED_FIXED', 'AVG_START', 'AVG_END', 'RED_LIGHT', 'LANE', 'STOP_LINE', 'POLICE_POST',
        'DUMMY'];
    public const CONFIRMED = 0.90;
    private const FLAG_LOCKED = 4;
    private const EDITABLE = ['type', 'speed_limit', 'heading'];

    private readonly Audit $audit;

    public function __construct(private readonly PDO $pdo)
    {
        $this->audit = new Audit($pdo);
    }

    /** ACTIVE with at least 0.90: the admin saw the camera (or a photo of it). */
    public function confirm(int $adminId, int $id, DateTimeImmutable $now): void
    {
        $this->change($adminId, 'confirm', $id, $now, function (array $row) use ($now): array {
            $time = $now->format('Y-m-d H:i:s');

            return [
                'status' => 'ACTIVE',
                'confidence' => max((float) $row['confidence'], self::CONFIRMED),
                'activated_at' => $row['activated_at'] ?? $time,
                'last_positive_at' => $time,
            ];
        });
    }

    /** Off the apps: a candidate is REJECTED, a distributed object REMOVED. */
    public function reject(int $adminId, int $id, DateTimeImmutable $now): void
    {
        $this->change($adminId, 'reject', $id, $now, static fn (array $row): array => [
            'status' => $row['status'] === 'CANDIDATE' ? 'REJECTED' : 'REMOVED',
        ]);
    }

    /**
     * @param array{type?: string, speed_limit?: int|null, heading?: int|null} $values
     */
    public function edit(int $adminId, int $id, array $values, DateTimeImmutable $now): void
    {
        self::validate($values);
        $this->change($adminId, 'edit', $id, $now, static fn (): array => array_intersect_key(
            $values,
            array_flip(self::EDITABLE),
        ));
    }

    public function lock(int $adminId, int $id, bool $locked, DateTimeImmutable $now): void
    {
        $this->change($adminId, $locked ? 'lock' : 'unlock', $id, $now, static fn (array $row): array => [
            'flags' => $locked ? (int) $row['flags'] | self::FLAG_LOCKED : (int) $row['flags'] & ~self::FLAG_LOCKED,
        ]);
    }

    /** Two points of one camera → one: [$keep] stays with the better confidence, [$other] is REMOVED. */
    public function merge(int $adminId, int $keep, int $other, DateTimeImmutable $now): void
    {
        if ($keep === $other) {
            throw new InvalidArgumentException('Cannot merge a camera with itself');
        }
        $this->pdo->beginTransaction();
        try {
            $version = Versions::next($this->pdo);
            $a = $this->row($keep);
            $b = $this->row($other);
            $time = $now->format('Y-m-d H:i:s');
            $osmId = $a['osm_id'] ?? $b['osm_id'];
            $this->pdo->prepare(
                'UPDATE cameras SET status = ?, osm_id = NULL, version = ?, updated_at = ? WHERE id = ?',
            )->execute(['REMOVED', $version, $time, $other]);
            $this->pdo->prepare(
                'UPDATE cameras SET confidence = ?, osm_id = ?, flags = flags | ?, version = ?, updated_at = ?'
                . ' WHERE id = ?',
            )->execute([
                max((float) $a['confidence'], (float) $b['confidence']),
                $osmId,
                (int) $b['flags'] & 2,
                $version,
                $time,
                $keep,
            ]);
            foreach (['reports', 'votes'] as $table) {
                $this->pdo->prepare("UPDATE {$table} SET target_id = ? WHERE target_kind = 'camera' AND target_id = ?")
                    ->execute([$keep, $other]);
            }
            foreach (['start_id', 'end_id'] as $column) {
                $this->pdo->prepare("UPDATE IGNORE avg_sections SET {$column} = ? WHERE {$column} = ?")
                    ->execute([$keep, $other]);
            }
            $this->audit->log($adminId, 'merge', "camera:{$keep}", ['merged' => $other, 'removed' => $b], $now);
            $this->pdo->commit();
        } catch (Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }
    }

    /**
     * @param callable(array<string, mixed>): array<string, mixed> $update new column values
     */
    private function change(int $adminId, string $action, int $id, DateTimeImmutable $now, callable $update): void
    {
        $this->pdo->beginTransaction();
        try {
            $row = $this->row($id);
            $values = $update($row);
            $before = array_intersect_key($row, $values);
            $values['version'] = Versions::next($this->pdo);
            $values['updated_at'] = $now->format('Y-m-d H:i:s');
            $sets = implode(', ', array_map(static fn (string $c): string => "{$c} = ?", array_keys($values)));
            $this->pdo->prepare("UPDATE cameras SET {$sets} WHERE id = ?")
                ->execute([...array_values($values), $id]);
            $delta = round((float) ($values['confidence'] ?? $row['confidence']) - (float) $row['confidence'], 3);
            if ($delta !== 0.0) {
                $this->pdo->prepare(
                    'INSERT INTO confidence_log (camera_id, delta, reason, ref_id, created_at)'
                    . " VALUES (?, ?, 'admin', ?, ?)",
                )->execute([$id, $delta, $adminId, $values['updated_at']]);
            }
            unset($values['version'], $values['updated_at']);
            $this->audit->log($adminId, $action, "camera:{$id}", ['before' => $before, 'after' => $values], $now);
            $this->pdo->commit();
        } catch (Throwable $e) {
            $this->pdo->rollBack();
            throw $e;
        }
    }

    /** @return array<string, mixed> */
    private function row(int $id): array
    {
        $find = $this->pdo->prepare('SELECT * FROM cameras WHERE id = ? FOR UPDATE');
        $find->execute([$id]);
        $row = $find->fetch();
        if (!is_array($row)) {
            throw new InvalidArgumentException("No camera {$id}");
        }

        /** @var array<string, mixed> $row */
        return $row;
    }

    /** @param array<string, mixed> $values */
    private static function validate(array $values): void
    {
        $type = $values['type'] ?? 'SPEED_FIXED';
        $limit = $values['speed_limit'] ?? null;
        $heading = $values['heading'] ?? null;
        $ok = in_array($type, self::TYPES, true)
            && ($limit === null || (is_int($limit) && $limit >= 5 && $limit <= 150 && $limit % 5 === 0))
            && ($heading === null || (is_int($heading) && $heading >= 0 && $heading < 360));
        if (!$ok) {
            throw new InvalidArgumentException('Invalid type, limit (5..150, step 5) or heading (0..359)');
        }
    }
}

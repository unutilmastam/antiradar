<?php

declare(strict_types=1);

namespace Ogoh\Admin;

use DateTimeImmutable;
use PDO;

/** Read side of the admin pages (docs/04-backend-api.md §5). */
final class AdminQueries
{
    private const MAP_LIMIT = 5000;
    private const QUEUE_LIMIT = 100;
    private const CONFLICT_DAYS = 30;
    private const CONFLICT_VOTES = 3;
    private const OLD_CANDIDATE_DAYS = 14;

    public function __construct(private readonly PDO $pdo)
    {
    }

    /**
     * Map points in a box: [id, type, lat, lng, heading, status, confidence, flags]; live events have
     * status LIVE.
     *
     * @return list<list<int|float|string|null>>
     */
    public function mapPoints(float $south, float $west, float $north, float $east, DateTimeImmutable $now): array
    {
        $box = [$south, $north, $west, $east];
        $cameras = $this->pdo->prepare(
            'SELECT id, type, lat, lng, heading, status, confidence, flags FROM cameras'
            . " WHERE status IN ('ACTIVE', 'STALE', 'CANDIDATE') AND lat BETWEEN ? AND ? AND lng BETWEEN ? AND ?"
            . ' LIMIT ' . self::MAP_LIMIT,
        );
        $cameras->execute($box);
        $live = $this->pdo->prepare(
            "SELECT id, type, lat, lng, heading, 'LIVE' AS status, 1 AS confidence, 0 AS flags FROM live_events"
            . ' WHERE expires_at > ? AND lat BETWEEN ? AND ? AND lng BETWEEN ? AND ?',
        );
        $live->execute([$now->format('Y-m-d H:i:s'), ...$box]);
        $points = [];
        foreach ([...$cameras->fetchAll(PDO::FETCH_NUM), ...$live->fetchAll(PDO::FETCH_NUM)] as $row) {
            $points[] = [
                (int) $row[0],
                (string) $row[1],
                (float) $row[2],
                (float) $row[3],
                $row[4] === null ? null : (int) $row[4],
                (string) $row[5],
                round((float) $row[6], 3),
                (int) $row[7],
            ];
        }

        return $points;
    }

    /** @return array<string, mixed>|null */
    public function camera(int $id): ?array
    {
        $row = $this->one('SELECT * FROM cameras WHERE id = ?', [$id]);
        if ($row === null) {
            return null;
        }
        $row['log'] = $this->all(
            'SELECT delta, reason, ref_id, created_at FROM confidence_log WHERE camera_id = ?'
            . ' ORDER BY id DESC LIMIT 100',
            [$id],
        );
        $row['votes'] = $this->all(
            "SELECT device_id, value, weight, created_at FROM votes WHERE target_kind = 'camera' AND target_id = ?"
            . ' ORDER BY id DESC LIMIT 50',
            [$id],
        );
        $row['reports'] = $this->all(
            "SELECT device_id, type, source, outcome, created_at FROM reports WHERE target_kind = 'camera'"
            . ' AND target_id = ? ORDER BY id DESC LIMIT 50',
            [$id],
        );
        $row['nearby'] = $this->all(
            'SELECT id, type, status, confidence FROM cameras WHERE id <> ?'
            . " AND status IN ('ACTIVE', 'STALE', 'CANDIDATE')"
            . ' AND lat BETWEEN ? AND ? AND lng BETWEEN ? AND ? LIMIT 10',
            [$id, (float) $row['lat'] - 0.0006, (float) $row['lat'] + 0.0006, (float) $row['lng'] - 0.0008,
                (float) $row['lng'] + 0.0008],
        );

        return $row;
    }

    /**
     * "Ko'rib chiqish kerak": votes both ways, passive candidates, candidates waiting long.
     *
     * @return array{conflicts: list<array<string, mixed>>, passive: list<array<string, mixed>>,
     *     waiting: list<array<string, mixed>>}
     */
    public function queue(DateTimeImmutable $now): array
    {
        $since = $now->modify('-' . self::CONFLICT_DAYS . ' days')->format('Y-m-d H:i:s');

        return [
            'conflicts' => $this->all(
                'SELECT c.id, c.type, c.status, c.confidence, SUM(v.value > 0) AS yes, SUM(v.value < 0) AS no'
                . " FROM votes v JOIN cameras c ON c.id = v.target_id WHERE v.target_kind = 'camera'"
                . ' AND v.created_at >= ? GROUP BY c.id, c.type, c.status, c.confidence'
                . ' HAVING yes >= ? AND no >= ? ORDER BY no DESC LIMIT ' . self::QUEUE_LIMIT,
                [$since, self::CONFLICT_VOTES, self::CONFLICT_VOTES],
            ),
            'passive' => $this->all(
                "SELECT id, type, confidence, limit_guess, created_at FROM cameras WHERE status = 'CANDIDATE'"
                . ' AND flags & 8 = 8 ORDER BY confidence DESC LIMIT ' . self::QUEUE_LIMIT,
            ),
            'waiting' => $this->all(
                "SELECT id, type, confidence, created_at FROM cameras WHERE status = 'CANDIDATE' AND flags & 8 = 0"
                . ' AND created_at < ? ORDER BY created_at LIMIT ' . self::QUEUE_LIMIT,
                [$now->modify('-' . self::OLD_CANDIDATE_DAYS . ' days')->format('Y-m-d H:i:s')],
            ),
        ];
    }

    /** @return list<array<string, mixed>> */
    public function devices(bool $blockedOnly): array
    {
        return $this->all(
            'SELECT d.id, d.trust, d.platform, d.model, d.app_version, d.blocked, d.lab, d.last_seen_at,'
            . ' (SELECT COUNT(*) FROM reports r WHERE r.device_id = d.id) AS reports,'
            . ' (SELECT COUNT(*) FROM votes v WHERE v.device_id = d.id) AS votes FROM devices d'
            . ($blockedOnly ? ' WHERE d.blocked = 1' : '')
            . ' ORDER BY reports DESC, d.last_seen_at DESC LIMIT 200',
        );
    }

    /**
     * 02 §9 quality numbers and the cron jobs.
     *
     * @return array{active: list<array<string, mixed>>, age_days: float|null, activation_hours: float|null,
     *     no_share: float|null, jobs: list<array<string, mixed>>}
     */
    public function stats(DateTimeImmutable $now): array
    {
        $time = $now->format('Y-m-d H:i:s');
        $age = $this->one(
            "SELECT AVG(TIMESTAMPDIFF(HOUR, COALESCE(last_positive_at, created_at), ?)) / 24 AS v FROM cameras"
            . " WHERE status = 'ACTIVE'",
            [$time],
        );
        $hours = array_map(
            static fn (array $r): float => (float) $r['h'],
            $this->all(
                'SELECT TIMESTAMPDIFF(MINUTE, created_at, activated_at) / 60 AS h FROM cameras'
                . ' WHERE activated_at >= ? ORDER BY h',
                [$now->modify('-90 days')->format('Y-m-d H:i:s')],
            ),
        );
        $votes = $this->one(
            'SELECT SUM(v.value < 0) AS no, COUNT(*) AS n FROM votes v JOIN cameras c ON c.id = v.target_id'
            . " WHERE v.target_kind = 'camera' AND c.status = 'ACTIVE' AND v.created_at >= ?",
            [$now->modify('-30 days')->format('Y-m-d H:i:s')],
        );
        $n = (int) ($votes['n'] ?? 0);

        return [
            'active' => $this->all(
                "SELECT COALESCE(country, '—') AS country, COUNT(*) AS n FROM cameras WHERE status = 'ACTIVE'"
                . ' GROUP BY country ORDER BY n DESC',
            ),
            'age_days' => isset($age['v']) ? round((float) $age['v'], 1) : null,
            'activation_hours' => $hours === [] ? null : round($hours[intdiv(count($hours), 2)], 1),
            'no_share' => $n === 0 ? null : round((int) $votes['no'] / $n, 3),
            'jobs' => $this->all('SELECT job, last_run_at, last_ok_at FROM job_state ORDER BY job'),
        ];
    }

    /** @return list<array<string, mixed>> */
    public function audit(): array
    {
        return $this->all(
            'SELECT l.created_at, a.login, l.action, l.target, l.payload FROM audit_log l'
            . ' LEFT JOIN admin_users a ON a.id = l.admin_id ORDER BY l.id DESC LIMIT 200',
        );
    }

    /**
     * @param list<int|float|string> $params
     * @return list<array<string, mixed>>
     */
    private function all(string $sql, array $params = []): array
    {
        $statement = $this->pdo->prepare($sql);
        $statement->execute($params);

        /** @var list<array<string, mixed>> */
        return $statement->fetchAll(PDO::FETCH_ASSOC);
    }

    /**
     * @param list<int|float|string> $params
     * @return array<string, mixed>|null
     */
    private function one(string $sql, array $params = []): ?array
    {
        $statement = $this->pdo->prepare($sql);
        $statement->execute($params);
        $row = $statement->fetch(PDO::FETCH_ASSOC);

        /** @var array<string, mixed>|null */
        return is_array($row) ? $row : null;
    }
}

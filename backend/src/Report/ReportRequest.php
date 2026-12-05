<?php

declare(strict_types=1);

namespace Ogoh\Report;

use DateTimeImmutable;
use InvalidArgumentException;

/**
 * Validated body of POST /v1/reports (docs/04-backend-api.md §3.5). Reports wait in the client's
 * outbox while offline, so a timestamp up to 7 days old is accepted.
 */
final class ReportRequest
{
    public const TYPES = ['MOBILE_RADAR', 'POLICE_POST', 'SPEED_FIXED', 'RED_LIGHT', 'LANE', 'STOP_LINE', 'AVG_START'];
    public const LIVE_TYPES = ['MOBILE_RADAR', 'POLICE_POST'];
    private const UUID = '/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/';
    private const MAX_AGE_S = 7 * 86400;
    private const MAX_AHEAD_S = 300;

    private function __construct(
        public readonly string $clientId,
        public readonly string $type,
        public readonly float $lat,
        public readonly float $lng,
        public readonly ?int $heading,
        public readonly ?int $speedKmh,
        public readonly ?int $accuracy,
        public readonly string $source,
    ) {
    }

    public function isLive(): bool
    {
        return in_array($this->type, self::LIVE_TYPES, true);
    }

    /** @throws InvalidArgumentException with a message safe to return to the client */
    public static function fromBody(mixed $body, DateTimeImmutable $now): self
    {
        if (!is_array($body)) {
            throw new InvalidArgumentException('JSON object expected');
        }
        $clientId = $body['client_id'] ?? null;
        if (!is_string($clientId) || preg_match(self::UUID, strtolower($clientId)) !== 1) {
            throw new InvalidArgumentException('client_id must be a UUID');
        }
        $type = $body['type'] ?? null;
        if (!in_array($type, self::TYPES, true)) {
            throw new InvalidArgumentException('unknown type');
        }
        $source = $body['source'] ?? 'button';
        if (!in_array($source, ['button', 'laser'], true)) {
            throw new InvalidArgumentException('source must be button or laser');
        }
        $ts = $body['ts'] ?? null;
        $nowTs = $now->getTimestamp();
        if (!is_int($ts) || $ts < $nowTs - self::MAX_AGE_S || $ts > $nowTs + self::MAX_AHEAD_S) {
            throw new InvalidArgumentException('ts out of range');
        }

        return new self(
            strtolower($clientId),
            $type,
            Input::coordinate($body, 'lat', 90.0),
            Input::coordinate($body, 'lng', 180.0),
            Input::optionalInt($body, 'heading', 0, 359),
            Input::optionalInt($body, 'speed_kmh', 0, 400),
            Input::optionalInt($body, 'accuracy', 0, 10000),
            $source,
        );
    }
}

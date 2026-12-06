<?php

declare(strict_types=1);

namespace Ogoh\Vote;

use DateTimeImmutable;
use InvalidArgumentException;
use Ogoh\Report\Input;

/** Validated body of POST /v1/votes (docs/04-backend-api.md §3.6). */
final class VoteRequest
{
    private const UUID = '/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/';
    private const MAX_AGE_S = 7 * 86400;
    private const MAX_AHEAD_S = 300;

    private function __construct(
        public readonly string $clientId,
        public readonly string $kind,
        public readonly int $objectId,
        public readonly int $value,
        public readonly int $ts,
        public readonly float $lat,
        public readonly float $lng,
    ) {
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
        $kind = $body['kind'] ?? 'camera';
        if (!in_array($kind, ['camera', 'live'], true)) {
            throw new InvalidArgumentException('kind must be camera or live');
        }
        $objectId = $body['object_id'] ?? null;
        if (!is_int($objectId) || $objectId < 1) {
            throw new InvalidArgumentException('object_id must be a positive integer');
        }
        $value = $body['value'] ?? null;
        if ($value !== 1 && $value !== -1) {
            throw new InvalidArgumentException('value must be 1 or -1');
        }
        $ts = $body['ts'] ?? null;
        $nowTs = $now->getTimestamp();
        if (!is_int($ts) || $ts < $nowTs - self::MAX_AGE_S || $ts > $nowTs + self::MAX_AHEAD_S) {
            throw new InvalidArgumentException('ts out of range');
        }

        return new self(
            strtolower($clientId),
            $kind,
            $objectId,
            $value,
            $ts,
            Input::coordinate($body, 'lat', 90.0),
            Input::coordinate($body, 'lng', 180.0),
        );
    }
}

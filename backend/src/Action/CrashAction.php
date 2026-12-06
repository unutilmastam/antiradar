<?php

declare(strict_types=1);

namespace Ogoh\Action;

use Ogoh\Clock;
use Ogoh\Crash\CrashStore;
use Ogoh\Http\ApiException;
use Ogoh\Http\RateLimiter;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

/**
 * POST /v1/crash — ACRA JSON (docs/04-backend-api.md §3.9). Unsigned: a crash can happen
 * before the device is registered; limited per IP instead.
 */
final class CrashAction
{
    public function __construct(
        private readonly CrashStore $store,
        private readonly RateLimiter $limiter,
        private readonly Clock $clock,
    ) {
    }

    public function __invoke(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $now = $this->clock->now();
        $ip = (string) ($request->getServerParams()['REMOTE_ADDR'] ?? '');
        $limited = $this->limiter->hit(self::ipKey($ip), 'crash', $now);
        if ($limited !== null) {
            throw ApiException::rateLimited($request, $limited[1]);
        }
        $raw = (string) $request->getBody();
        if (strlen($raw) > CrashStore::MAX_BYTES) {
            throw new ApiException($request, 413, 'too_large', 'Report over ' . CrashStore::MAX_BYTES . ' bytes');
        }
        $report = json_decode($raw, true);
        if (!is_array($report) || array_is_list($report)) {
            throw ApiException::badRequest($request, 'Expected an ACRA JSON object');
        }
        $this->store->save($report, $now);

        return $response->withStatus(204);
    }

    /** rate_limits keys are 24 chars; the address itself is not stored. */
    public static function ipKey(string $ip): string
    {
        return 'cr_' . substr(hash('sha256', 'crash|' . $ip), 0, 21);
    }
}

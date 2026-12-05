<?php

declare(strict_types=1);

namespace Ogoh\Action;

use Ogoh\Clock;
use Ogoh\Http\ApiException;
use Ogoh\Http\HmacAuthMiddleware;
use Ogoh\Http\RateLimiter;
use Ogoh\Live\LiveQuery;
use PDO;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

/** GET /v1/live?lat=&lng=&r= (docs/04-backend-api.md §3.4). */
final class LiveAction
{
    public function __construct(private readonly PDO $pdo, private readonly Clock $clock)
    {
    }

    public function __invoke(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $now = $this->clock->now();
        $deviceId = (string) $request->getAttribute(HmacAuthMiddleware::DEVICE_ATTRIBUTE);
        $query = $request->getQueryParams();
        $lat = self::number($query['lat'] ?? null);
        $lng = self::number($query['lng'] ?? null);
        $radius = self::number($query['r'] ?? '30');
        if ($lat === null || $lng === null || $radius === null || abs($lat) > 90 || abs($lng) > 180 || $radius <= 0) {
            throw ApiException::badRequest($request, 'lat, lng and r must be numbers');
        }
        $refused = (new RateLimiter($this->pdo))->hit($deviceId, 'live', $now);
        if ($refused !== null) {
            throw ApiException::rateLimited($request, $refused[1]);
        }

        return Json::write($response, (new LiveQuery($this->pdo))->around($deviceId, $lat, $lng, $radius, $now));
    }

    private static function number(mixed $value): ?float
    {
        return is_string($value) && is_numeric($value) && strlen($value) <= 16 ? (float) $value : null;
    }
}

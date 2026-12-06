<?php

declare(strict_types=1);

namespace Ogoh\Action;

use InvalidArgumentException;
use Ogoh\Clock;
use Ogoh\Http\ApiException;
use Ogoh\Http\HmacAuthMiddleware;
use Ogoh\Http\RateLimiter;
use Ogoh\Telemetry\TelemetryService;
use PDO;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

/** POST /v1/telemetry/laser-raw (docs/04-backend-api.md §3.7): lab devices only. */
final class TelemetryLaserRawAction
{
    public function __construct(private readonly PDO $pdo, private readonly Clock $clock)
    {
    }

    public function __invoke(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $now = $this->clock->now();
        $deviceId = (string) $request->getAttribute(HmacAuthMiddleware::DEVICE_ATTRIBUTE);
        $lab = $this->pdo->prepare('SELECT lab FROM devices WHERE id = ?');
        $lab->execute([$deviceId]);
        if ((int) $lab->fetchColumn() !== 1) {
            throw ApiException::forbidden($request, 'not_lab_device', 'Only lab devices upload laser recordings');
        }
        $refused = (new RateLimiter($this->pdo))->hit($deviceId, 'telemetry', $now);
        if ($refused !== null) {
            throw ApiException::rateLimited($request, $refused[1]);
        }
        try {
            $result = (new TelemetryService($this->pdo))->laserRaw($deviceId, $request->getParsedBody(), $now);
        } catch (InvalidArgumentException $e) {
            throw ApiException::badRequest($request, $e->getMessage());
        }

        return Json::write($response, $result);
    }
}

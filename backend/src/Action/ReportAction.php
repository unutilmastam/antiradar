<?php

declare(strict_types=1);

namespace Ogoh\Action;

use InvalidArgumentException;
use Ogoh\Clock;
use Ogoh\Http\ApiException;
use Ogoh\Http\HmacAuthMiddleware;
use Ogoh\Http\RateLimiter;
use Ogoh\Report\ReportRequest;
use Ogoh\Report\ReportService;
use Ogoh\Signal\Confidence;
use PDO;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

/** POST /v1/reports (docs/04-backend-api.md §3.5). */
final class ReportAction
{
    public function __construct(private readonly PDO $pdo, private readonly Clock $clock)
    {
    }

    public function __invoke(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $now = $this->clock->now();
        $deviceId = (string) $request->getAttribute(HmacAuthMiddleware::DEVICE_ATTRIBUTE);
        try {
            $report = ReportRequest::fromBody($request->getParsedBody(), $now);
        } catch (InvalidArgumentException $e) {
            throw ApiException::badRequest($request, $e->getMessage());
        }
        $refused = (new RateLimiter($this->pdo))->hit($deviceId, 'reports', $now);
        if ($refused !== null) {
            if ($refused[0] === 'rep_day') {
                (new Confidence($this->pdo))->markSpam($deviceId);
            }
            throw ApiException::rateLimited($request, $refused[1]);
        }

        return Json::write($response, (new ReportService($this->pdo))->submit($deviceId, $report, $now));
    }
}

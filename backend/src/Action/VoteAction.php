<?php

declare(strict_types=1);

namespace Ogoh\Action;

use InvalidArgumentException;
use Ogoh\Clock;
use Ogoh\Http\ApiException;
use Ogoh\Http\HmacAuthMiddleware;
use Ogoh\Http\RateLimiter;
use Ogoh\Vote\VoteRequest;
use Ogoh\Vote\VoteService;
use PDO;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

/** POST /v1/votes (docs/04-backend-api.md §3.6). */
final class VoteAction
{
    public function __construct(private readonly PDO $pdo, private readonly Clock $clock)
    {
    }

    public function __invoke(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $now = $this->clock->now();
        $deviceId = (string) $request->getAttribute(HmacAuthMiddleware::DEVICE_ATTRIBUTE);
        try {
            $vote = VoteRequest::fromBody($request->getParsedBody(), $now);
        } catch (InvalidArgumentException $e) {
            throw ApiException::badRequest($request, $e->getMessage());
        }
        $refused = (new RateLimiter($this->pdo))->hit($deviceId, 'votes', $now);
        if ($refused !== null) {
            throw ApiException::rateLimited($request, $refused[1]);
        }

        return Json::write($response, ['status' => (new VoteService($this->pdo))->submit($deviceId, $vote, $now)]);
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Http;

use Psr\Http\Message\ServerRequestInterface;
use Slim\Exception\HttpSpecializedException;

/**
 * HTTP error with an explicit API error code (docs/04-backend-api.md §3: {"error":{"code":...}}).
 */
final class ApiException extends HttpSpecializedException
{
    public function __construct(
        ServerRequestInterface $request,
        int $status,
        public readonly string $errorCode,
        string $message,
        public readonly ?int $retryAfter = null,
    ) {
        parent::__construct($request, $message);
        $this->code = $status;
    }

    public static function badRequest(ServerRequestInterface $request, string $message): self
    {
        return new self($request, 400, 'bad_request', $message);
    }

    public static function rateLimited(ServerRequestInterface $request, int $retryAfter): self
    {
        return new self($request, 429, 'rate_limited', 'Too many requests', $retryAfter);
    }

    public static function forbidden(ServerRequestInterface $request, string $code, string $message): self
    {
        return new self($request, 403, $code, $message);
    }

    public static function unauthorized(ServerRequestInterface $request, string $message): self
    {
        return new self($request, 401, 'unauthorized', $message);
    }
}

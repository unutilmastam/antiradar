<?php

declare(strict_types=1);

namespace Ogoh\Http;

use Ogoh\Clock;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Psr\Http\Server\MiddlewareInterface;
use Psr\Http\Server\RequestHandlerInterface;

/**
 * Every response carries the server time, so clients can correct their clock (04 §2.2).
 */
final class DateHeaderMiddleware implements MiddlewareInterface
{
    public function __construct(private readonly Clock $clock)
    {
    }

    public function process(ServerRequestInterface $request, RequestHandlerInterface $handler): ResponseInterface
    {
        return $handler->handle($request)
            ->withHeader('Date', $this->clock->now()->format('D, d M Y H:i:s') . ' GMT');
    }
}

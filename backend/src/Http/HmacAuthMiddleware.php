<?php

declare(strict_types=1);

namespace Ogoh\Http;

use Ogoh\Clock;
use Ogoh\Device\DeviceRepository;
use Ogoh\Security\RequestSignature;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Psr\Http\Server\MiddlewareInterface;
use Psr\Http\Server\RequestHandlerInterface;

/**
 * Verifies X-Device-Id / X-Timestamp / X-Signature (docs/04-backend-api.md §2.2).
 * On success the request carries the "device_id" attribute.
 */
final class HmacAuthMiddleware implements MiddlewareInterface
{
    public const DEVICE_ATTRIBUTE = 'device_id';

    public function __construct(
        private readonly DeviceRepository $devices,
        private readonly Clock $clock,
    ) {
    }

    public function process(ServerRequestInterface $request, RequestHandlerInterface $handler): ResponseInterface
    {
        $deviceId = $request->getHeaderLine('X-Device-Id');
        $timestamp = $request->getHeaderLine('X-Timestamp');
        $signature = $request->getHeaderLine('X-Signature');
        if ($deviceId === '' || $signature === '' || !ctype_digit($timestamp)) {
            throw ApiException::unauthorized($request, 'Missing signature headers');
        }

        $now = $this->clock->now();
        if (abs($now->getTimestamp() - (int) $timestamp) > RequestSignature::MAX_SKEW_SECONDS) {
            throw new ApiException($request, 401, 'clock_skew', 'Timestamp too far from server time');
        }

        $secret = $this->devices->secretFor($deviceId);
        $body = (string) $request->getBody();
        $request->getBody()->rewind();
        $uri = $request->getUri();
        $target = $uri->getPath() . ($uri->getQuery() !== '' ? '?' . $uri->getQuery() : '');
        $valid = $secret !== null && RequestSignature::verify(
            $secret,
            $signature,
            $request->getMethod(),
            $target,
            (int) $timestamp,
            $body,
        );
        if (!$valid) {
            throw ApiException::unauthorized($request, 'Bad signature');
        }

        $this->devices->touch($deviceId, $now);

        return $handler->handle($request->withAttribute(self::DEVICE_ATTRIBUTE, $deviceId));
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Action;

use InvalidArgumentException;
use Ogoh\Clock;
use Ogoh\Device\DeviceRepository;
use Ogoh\Device\RegisterRequest;
use Ogoh\Http\ApiException;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

/**
 * POST /v1/devices/register (docs/04-backend-api.md §2.1). Unsigned.
 */
final class RegisterDeviceAction
{
    public function __construct(
        private readonly DeviceRepository $devices,
        private readonly Clock $clock,
    ) {
    }

    public function __invoke(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        try {
            $input = RegisterRequest::fromBody($request->getParsedBody());
        } catch (InvalidArgumentException $e) {
            throw ApiException::badRequest($request, $e->getMessage());
        }
        $device = $this->devices->register($input, $this->clock->now());

        return Json::write($response, [
            'device_id' => $device['device_id'],
            'device_secret' => base64_encode($device['secret']),
            'trust' => $device['trust'],
        ]);
    }
}

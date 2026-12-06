<?php

declare(strict_types=1);

namespace Ogoh\Action;

use Ogoh\Release\LatestRelease;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

/** GET /v1/app/latest — 204 until the first APK is published. */
final class AppLatestAction
{
    public function __construct(private readonly LatestRelease $release)
    {
    }

    public function __invoke(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $latest = $this->release->read();

        return $latest === null
            ? $response->withStatus(204)
            : Json::write($response, $latest)->withHeader('Cache-Control', 'public, max-age=300');
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Tests;

use Ogoh\AppFactory;
use Ogoh\Config;
use PHPUnit\Framework\TestCase;
use Slim\Psr7\Factory\ServerRequestFactory;

final class HealthTest extends TestCase
{
    public function testHealthReturnsOk(): void
    {
        $app = AppFactory::create(new Config(__DIR__, []));
        $request = (new ServerRequestFactory())->createServerRequest('GET', '/v1/health');

        $response = $app->handle($request);

        self::assertSame(200, $response->getStatusCode());
        self::assertStringStartsWith('application/json', $response->getHeaderLine('Content-Type'));
        self::assertSame('{"ok":true}', (string) $response->getBody());
    }

    public function testUnknownRouteReturnsJsonError(): void
    {
        $app = AppFactory::create(new Config(__DIR__, []));
        $request = (new ServerRequestFactory())->createServerRequest('GET', '/v1/nope');

        $response = $app->handle($request);

        self::assertSame(404, $response->getStatusCode());
        $body = json_decode((string) $response->getBody(), true, 512, JSON_THROW_ON_ERROR);
        self::assertIsArray($body);
        self::assertSame('not_found', $body['error']['code']);
    }
}

<?php

declare(strict_types=1);

namespace Ogoh\Tests\Integration;

use Ogoh\AppFactory;
use Ogoh\Security\RequestSignature;
use Psr\Http\Message\ResponseInterface;
use Slim\Psr7\Factory\ServerRequestFactory;
use Slim\Psr7\Factory\StreamFactory;

/** Registers devices and sends signed requests through the app (for DatabaseTestCase tests). */
trait SignedClient
{
    /** @var array<string, string> device id => secret */
    private array $secrets = [];
    private int $installs = 0;

    private function device(): string
    {
        $this->installs++;
        $installId = sprintf('3f2504e0-4f89-41d3-9a0c-%012d', $this->installs);
        $body = (string) json_encode(['install_id' => $installId, 'platform' => 'android']);
        $request = (new ServerRequestFactory())->createServerRequest('POST', '/v1/devices/register')
            ->withHeader('Content-Type', 'application/json')
            ->withBody((new StreamFactory())->createStream($body));
        $data = $this->json(AppFactory::create($this->config, $this->pdo, $this->clock)->handle($request));
        $this->secrets[(string) $data['device_id']] = base64_decode((string) $data['device_secret'], true) ?: '';

        return (string) $data['device_id'];
    }

    /** @param array<string, mixed>|null $body */
    private function send(string $device, string $method, string $target, ?array $body = null): ResponseInterface
    {
        $json = $body === null ? '' : (string) json_encode($body);
        $ts = $this->clock->now()->getTimestamp();
        $request = (new ServerRequestFactory())->createServerRequest($method, 'https://api.ogoh.uz' . $target)
            ->withHeader('X-Device-Id', $device)
            ->withHeader('X-Timestamp', (string) $ts)
            ->withHeader('X-Signature', RequestSignature::sign($this->secrets[$device], $method, $target, $ts, $json));
        if ($body !== null) {
            $request = $request->withHeader('Content-Type', 'application/json')
                ->withBody((new StreamFactory())->createStream($json));
        }

        return AppFactory::create($this->config, $this->pdo, $this->clock)->handle($request);
    }

    /** @return array<string, mixed> */
    private function json(ResponseInterface $response, int $status = 200): array
    {
        self::assertSame($status, $response->getStatusCode(), (string) $response->getBody());
        /** @var array<string, mixed> $data */
        $data = json_decode((string) $response->getBody(), true, 512, JSON_THROW_ON_ERROR);

        return $data;
    }

    private function uuid(): string
    {
        $hex = bin2hex(random_bytes(16));

        return sprintf(
            '%s-%s-4%s-a%s-%s',
            substr($hex, 0, 8),
            substr($hex, 8, 4),
            substr($hex, 13, 3),
            substr($hex, 17, 3),
            substr($hex, 20, 12),
        );
    }
}

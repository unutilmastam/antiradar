<?php

declare(strict_types=1);

namespace Ogoh\Action;

use Psr\Http\Message\ResponseInterface;

final class Json
{
    /**
     * @param array<string, mixed> $data
     */
    public static function write(ResponseInterface $response, array $data, int $status = 200): ResponseInterface
    {
        $json = json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_THROW_ON_ERROR);
        $response->getBody()->write($json);

        return $response
            ->withStatus($status)
            ->withHeader('Content-Type', 'application/json; charset=utf-8')
            ->withHeader('Cache-Control', 'no-store');
    }
}

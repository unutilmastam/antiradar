<?php

declare(strict_types=1);

namespace Ogoh\Action;

use Psr\Http\Message\ResponseFactoryInterface;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Ogoh\Admin\View;
use Ogoh\Http\ApiException;
use Slim\Exception\HttpException;
use Throwable;

/**
 * Renders every error in the API format: {"error":{"code":"...","message":"..."}}. Admin pages
 * (not /admin/api) get a short HTML page instead.
 */
final class JsonErrorHandler
{
    public function __construct(
        private readonly ResponseFactoryInterface $responseFactory,
        private readonly bool $debug,
    ) {
    }

    public function __invoke(
        ServerRequestInterface $request,
        Throwable $exception,
        bool $displayErrorDetails,
        bool $logErrors,
        bool $logErrorDetails,
    ): ResponseInterface {
        $status = $exception instanceof HttpException ? $exception->getCode() : 500;
        $code = $exception instanceof ApiException ? $exception->errorCode : match ($status) {
            400 => 'bad_request',
            401 => 'unauthorized',
            404 => 'not_found',
            405 => 'method_not_allowed',
            429 => 'rate_limited',
            default => 'server_error',
        };
        $message = $exception instanceof HttpException || $this->debug
            ? $exception->getMessage()
            : 'Internal error';

        if ($status >= 500 && $logErrors) {
            error_log((string) $exception);
        }

        if (self::isAdminPage($request)) {
            return self::html($this->responseFactory->createResponse($status), $status, $message);
        }

        $response = Json::write(
            $this->responseFactory->createResponse(),
            ['error' => ['code' => $code, 'message' => $message]],
            $status,
        );
        if ($exception instanceof ApiException && $exception->retryAfter !== null) {
            $response = $response->withHeader('Retry-After', (string) $exception->retryAfter);
        }

        return $response;
    }

    private static function isAdminPage(ServerRequestInterface $request): bool
    {
        $path = $request->getUri()->getPath();

        return ($path === '/admin' || str_starts_with($path, '/admin/')) && !str_starts_with($path, '/admin/api/');
    }

    private static function html(ResponseInterface $response, int $status, string $message): ResponseInterface
    {
        $response->getBody()->write(sprintf(
            '<!doctype html><html lang="uz"><meta charset="utf-8"><title>%d</title>'
            . '<link rel="stylesheet" href="/assets/admin/admin.css"><main class="narrow"><h1>Xato %d</h1>'
            . '<p>%s</p><p><a href="/admin">Bosh sahifa</a></p></main></html>',
            $status,
            $status,
            View::e($message),
        ));

        return View::secure($response->withHeader('Content-Type', 'text/html; charset=utf-8'));
    }
}

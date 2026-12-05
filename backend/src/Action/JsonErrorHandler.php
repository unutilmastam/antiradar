<?php

declare(strict_types=1);

namespace Ogoh\Action;

use Psr\Http\Message\ResponseFactoryInterface;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Ogoh\Http\ApiException;
use Slim\Exception\HttpException;
use Throwable;

/**
 * Renders every error in the API format: {"error":{"code":"...","message":"..."}}.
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
}

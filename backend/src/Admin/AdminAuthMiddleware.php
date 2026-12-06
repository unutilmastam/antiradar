<?php

declare(strict_types=1);

namespace Ogoh\Admin;

use Ogoh\Clock;
use Psr\Http\Message\ResponseFactoryInterface;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Psr\Http\Server\MiddlewareInterface;
use Psr\Http\Server\RequestHandlerInterface;

/**
 * Admin pages need a live session; a POST also needs the session's CSRF token in `_csrf`.
 * Pages without a session go to the login form.
 */
final class AdminAuthMiddleware implements MiddlewareInterface
{
    public const ATTRIBUTE = 'admin';

    public function __construct(
        private readonly Sessions $sessions,
        private readonly Clock $clock,
        private readonly ResponseFactoryInterface $responses,
    ) {
    }

    public function process(ServerRequestInterface $request, RequestHandlerInterface $handler): ResponseInterface
    {
        $token = $request->getCookieParams()[Sessions::COOKIE] ?? '';
        $admin = is_string($token) ? $this->sessions->find($token, $this->clock->now()) : null;
        if ($admin === null) {
            return $request->getMethod() === 'GET'
                ? $this->responses->createResponse(302)->withHeader('Location', '/admin/login')
                : View::secure($this->responses->createResponse(403));
        }
        if ($request->getMethod() !== 'GET') {
            $body = $request->getParsedBody();
            $csrf = is_array($body) ? ($body['_csrf'] ?? '') : '';
            if (!is_string($csrf) || !hash_equals($admin['csrf'], $csrf)) {
                return View::secure($this->responses->createResponse(403));
            }
        }

        return $handler->handle($request->withAttribute(self::ATTRIBUTE, $admin));
    }

    /** @return array{id: int, login: string, csrf: string} */
    public static function admin(ServerRequestInterface $request): array
    {
        /** @var array{id: int, login: string, csrf: string} */
        return $request->getAttribute(self::ATTRIBUTE);
    }
}

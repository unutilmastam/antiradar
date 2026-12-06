<?php

declare(strict_types=1);

namespace Ogoh\Action;

use Ogoh\Admin\View;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

/** GET /privacy — the privacy policy in Uzbek and Russian (docs/04-backend-api.md §3.10). */
final class PrivacyAction
{
    public function __construct(private readonly string $templates, private readonly string $contact)
    {
    }

    public function __invoke(ServerRequestInterface $request, ResponseInterface $response): ResponseInterface
    {
        $contact = $this->contact;
        ob_start();
        (static function (string $__file, string $contact): void {
            require $__file;
        })($this->templates . '/privacy.php', $contact);
        $response->getBody()->write((string) ob_get_clean());

        return View::secure($response->withHeader('Content-Type', 'text/html; charset=utf-8'))
            ->withHeader('Cache-Control', 'public, max-age=3600');
    }
}

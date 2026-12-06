<?php

declare(strict_types=1);

namespace Ogoh\Admin;

use Psr\Http\Message\ResponseInterface;
use RuntimeException;

/**
 * Plain PHP templates in templates/admin (docs/01-architecture.md §3). Templates print only
 * through View::e(); every page gets strict security headers and is never cached.
 */
final class View
{
    private const CSP = "default-src 'self'; img-src 'self' data: https://tile.openstreetmap.org;"
        . " style-src 'self'; script-src 'self'; form-action 'self'; frame-ancestors 'none'; base-uri 'none'";

    public function __construct(private readonly string $dir)
    {
    }

    public static function e(mixed $value): string
    {
        if ($value === null) {
            return '';
        }

        return htmlspecialchars(
            is_scalar($value) ? (string) $value : (string) json_encode($value, JSON_UNESCAPED_UNICODE),
            ENT_QUOTES | ENT_SUBSTITUTE,
            'UTF-8',
        );
    }

    /**
     * @param array<string, mixed> $vars
     * @param array{id: int, login: string, csrf: string}|null $admin
     */
    public function page(
        ResponseInterface $response,
        string $template,
        string $title,
        array $vars,
        ?array $admin,
        int $status = 200,
    ): ResponseInterface {
        $content = $this->capture($template, $vars + ['admin' => $admin]);
        $html = $this->capture('layout', [
            'title' => $title,
            'content' => $content,
            'admin' => $admin,
            'section' => $vars['section'] ?? '',
        ]);
        $response->getBody()->write($html);

        return self::secure($response->withStatus($status)->withHeader('Content-Type', 'text/html; charset=utf-8'));
    }

    public static function secure(ResponseInterface $response): ResponseInterface
    {
        return $response
            ->withHeader('Content-Security-Policy', self::CSP)
            ->withHeader('X-Content-Type-Options', 'nosniff')
            ->withHeader('Referrer-Policy', 'same-origin')
            ->withHeader('Cache-Control', 'no-store');
    }

    /** @param array<string, mixed> $vars */
    private function capture(string $template, array $vars): string
    {
        $file = $this->dir . '/' . $template . '.php';
        if (preg_match('/^[a-z_]+$/', $template) !== 1 || !is_file($file)) {
            throw new RuntimeException("No template {$template}");
        }
        ob_start();
        try {
            /** @param array<string, mixed> $__vars */
            (static function (string $__file, array $__vars): void {
                extract($__vars, EXTR_SKIP);
                include $__file;
            })($file, $vars);
        } finally {
            $html = (string) ob_get_clean();
        }

        return $html;
    }
}

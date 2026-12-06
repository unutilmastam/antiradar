<?php

declare(strict_types=1);

namespace Ogoh\Region;

use Ogoh\Config;
use Ogoh\Http\ApiException;
use Psr\Http\Message\ServerRequestInterface;

/** The country packs this server serves (COUNTRIES setting, docs/04-backend-api.md §3.2a). */
final class Packs
{
    /** @var non-empty-list<string> */
    public readonly array $codes;

    public function __construct(Config $config)
    {
        $this->codes = Countries::parse($config->get('COUNTRIES', Countries::DEFAULT));
    }

    /** `?country=` of a snapshot or delta request; the first pack when absent (apps before 7b). */
    public function fromRequest(ServerRequestInterface $request): string
    {
        $code = $request->getQueryParams()['country'] ?? $this->codes[0];
        if (!is_string($code) || !in_array($code, $this->codes, true)) {
            throw ApiException::badRequest($request, 'country must be one of ' . implode(',', $this->codes));
        }

        return $code;
    }
}

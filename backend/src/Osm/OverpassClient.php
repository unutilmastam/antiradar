<?php

declare(strict_types=1);

namespace Ogoh\Osm;

use RuntimeException;

/**
 * Downloads Uzbekistan enforcement data from Overpass (docs/02-data-pipeline.md §3).
 * Tries mirrors in order while time remains: a cron job must end within 50 s (04 §1).
 */
final class OverpassClient
{
    public const DEFAULT_URLS = 'https://overpass-api.de/api/interpreter,'
        . 'https://overpass.private.coffee/api/interpreter';

    private const QUERY = <<<'OVERPASS'
        [out:json][timeout:35];
        area["ISO3166-1"="UZ"][admin_level=2]->.uz;
        (
          node["highway"="speed_camera"](area.uz);
          relation["type"="enforcement"]["enforcement"~"^(maxspeed|average_speed|traffic_signals)$"](area.uz);
        );
        out body;
        >;
        out body qt;
        OVERPASS;

    /** Traffic signals for the cluster filter (02 §5.3 p.4); nodes only, without tags. */
    public const SIGNALS_QUERY = <<<'OVERPASS'
        [out:json][timeout:35];
        area["ISO3166-1"="UZ"][admin_level=2]->.uz;
        node["highway"="traffic_signals"](area.uz);
        out skel qt;
        OVERPASS;

    private const BUDGET_SECONDS = 45;

    /** @param list<string> $urls */
    public function __construct(private readonly array $urls)
    {
    }

    public static function fromConfig(string $commaSeparated): self
    {
        $urls = array_values(array_filter(array_map('trim', explode(',', $commaSeparated))));

        return new self($urls === [] ? explode(',', self::DEFAULT_URLS) : $urls);
    }

    /**
     * @return array<mixed>
     */
    public function fetch(string $query = self::QUERY): array
    {
        $started = microtime(true);
        $errors = [];
        foreach ($this->urls as $url) {
            $left = (int) (self::BUDGET_SECONDS - (microtime(true) - $started));
            if ($left < 10) {
                break;
            }
            try {
                return $this->request($url, $left, $query);
            } catch (RuntimeException $e) {
                $errors[] = $url . ': ' . $e->getMessage();
            }
        }

        throw new RuntimeException('Overpass failed: ' . implode('; ', $errors));
    }

    /**
     * @return array<mixed>
     */
    private function request(string $url, int $timeout, string $query): array
    {
        $context = stream_context_create(['http' => [
            'method' => 'POST',
            'header' => "Content-Type: application/x-www-form-urlencoded\r\nUser-Agent: ogoh-backend/1.0\r\n",
            'content' => http_build_query(['data' => $query]),
            'timeout' => $timeout,
            'ignore_errors' => true,
        ]]);
        $body = @file_get_contents($url, false, $context);
        $status = isset($http_response_header[0]) && preg_match('/\s(\d{3})\s/', $http_response_header[0], $m) === 1
            ? (int) $m[1]
            : 0;
        if ($body === false || $status !== 200) {
            throw new RuntimeException("HTTP {$status}");
        }
        $data = json_decode($body, true);
        if (!is_array($data) || !is_array($data['elements'] ?? null)) {
            throw new RuntimeException('not an Overpass JSON response');
        }
        if (isset($data['remark']) && is_string($data['remark']) && str_contains($data['remark'], 'error')) {
            throw new RuntimeException('Overpass remark: ' . $data['remark']);
        }

        return $data;
    }
}

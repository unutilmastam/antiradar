<?php

declare(strict_types=1);

// CI smoke test over real HTTP (php -S): register, signed request, wrong signature.
// Usage: php tests/http-smoke.php http://127.0.0.1:8080

require __DIR__ . '/../vendor/autoload.php';

use Ogoh\Security\RequestSignature;

$base = $argv[1] ?? 'http://127.0.0.1:8080';

/**
 * @param array<string, string> $headers
 * @return array{0: int, 1: string}
 */
$call = static function (string $method, string $url, array $headers = [], string $body = ''): array {
    $lines = [];
    foreach ($headers as $name => $value) {
        $lines[] = "{$name}: {$value}";
    }
    $context = stream_context_create(['http' => [
        'method' => $method,
        'header' => implode("\r\n", $lines),
        'content' => $body,
        'ignore_errors' => true,
    ]]);
    $response = (string) file_get_contents($url, false, $context);
    preg_match('/\s(\d{3})\s/', $http_response_header[0] ?? '', $m);

    return [(int) ($m[1] ?? 0), $response];
};

$check = static function (bool $ok, string $what): void {
    echo ($ok ? 'ok   ' : 'FAIL ') . $what . "\n";
    if (!$ok) {
        exit(1);
    }
};

$hex = bin2hex(random_bytes(16));
$installId = substr($hex, 0, 8) . '-' . substr($hex, 8, 4) . '-4' . substr($hex, 13, 3) . '-a'
    . substr($hex, 17, 3) . '-' . substr($hex, 20, 12);
$registerBody = (string) json_encode(['install_id' => $installId, 'platform' => 'android', 'os' => 29]);
[$status, $body] = $call('POST', $base . '/v1/devices/register', ['Content-Type' => 'application/json'], $registerBody);
$check($status === 200, "register → {$status}");
/** @var array{device_id: string, device_secret: string} $device */
$device = json_decode($body, true, 512, JSON_THROW_ON_ERROR);
$secret = (string) base64_decode($device['device_secret'], true);

$signed = static function (string $target, string $key) use ($base, $device, $call): array {
    $ts = time();

    return $call('GET', $base . $target, [
        'X-Device-Id' => $device['device_id'],
        'X-Timestamp' => (string) $ts,
        'X-Signature' => RequestSignature::sign($key, 'GET', $target, $ts, ''),
        'Accept-Encoding' => 'identity',
    ]);
};

[$status, $body] = $signed('/v1/cameras/snapshot', $secret);
$snapshot = json_decode($body, true);
$check($status === 200 && is_array($snapshot), "signed snapshot → {$status}");
$version = is_array($snapshot) ? ($snapshot['version'] ?? '?') : '?';
$check(is_array($snapshot) && is_array($snapshot['cameras'] ?? null), "snapshot version {$version}");

[$status, $body] = $signed('/v1/cameras/delta?since=0', $secret);
$check($status === 200, "signed delta → {$status}");

[$status, $body] = $signed('/v1/regions', $secret);
$regions = json_decode($body, true);
$check($status === 200 && is_array($regions) && is_array($regions['regions'] ?? null), "signed regions → {$status}");

[$status, $body] = $signed('/v1/cameras/snapshot?country=RU', $secret);
$check($status === 200, "RU pack snapshot → {$status}");

[$status] = $signed('/v1/cameras/snapshot', random_bytes(32));
$check($status === 401, "wrong signature → {$status}");

[$status, $body] = $call('GET', $base . '/admin/login');
$check($status === 200 && str_contains($body, 'name="code"'), "admin login form → {$status}");

$form = ['Content-Type' => 'application/x-www-form-urlencoded'];
[$status] = $call('POST', $base . '/admin/camera?id=1', $form, 'action=confirm');
$check($status === 403, "admin action without session → {$status}");

[$status, $body] = $call('GET', $base . '/privacy');
$check($status === 200 && str_contains($body, 'Maxfiylik'), "privacy page → {$status}");

[$status] = $call('GET', $base . '/v1/app/latest');
$check(in_array($status, [200, 204], true), "app latest → {$status}");

[$status] = $call('POST', $base . '/v1/crash', ['Content-Type' => 'application/json'], '{"STACK_TRACE":"smoke"}');
$check($status === 204, "crash report → {$status}");

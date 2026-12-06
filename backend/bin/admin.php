<?php

declare(strict_types=1);

/*
 * Admin accounts (docs/04-backend-api.md §5), from the cPanel Terminal:
 *   php bin/admin.php create <login>   new admin; asks for the password, prints the 2FA key
 *   php bin/admin.php reset <login>    new password and 2FA key; ends the admin's sessions
 */

use Ogoh\Admin\AdminUsers;
use Ogoh\Admin\Totp;
use Ogoh\Clock;
use Ogoh\Config;
use Ogoh\Database;

require __DIR__ . '/../vendor/autoload.php';

$command = $argv[1] ?? '';
$login = $argv[2] ?? '';
if (!in_array($command, ['create', 'reset'], true) || $login === '') {
    fwrite(STDERR, "Usage: php bin/admin.php create|reset <login>\n");
    exit(2);
}

$tty = function_exists('posix_isatty') && posix_isatty(STDIN);
fwrite(STDERR, 'Password (' . AdminUsers::MIN_PASSWORD . '+ characters): ');
if ($tty) {
    shell_exec('stty -echo');
}
$password = rtrim((string) fgets(STDIN), "\r\n");
if ($tty) {
    shell_exec('stty echo');
}
fwrite(STDERR, "\n");

$users = new AdminUsers(Database::connect(Config::load(dirname(__DIR__))));
try {
    $secret = $command === 'create'
        ? $users->create($login, $password, (new Clock())->now())
        : $users->reset($login, $password);
} catch (InvalidArgumentException $e) {
    fwrite(STDERR, $e->getMessage() . "\n");
    exit(1);
}

echo "2FA key (enter it in the authenticator app): {$secret}\n";
echo 'Or open: ' . Totp::uri($secret, $login) . "\n";

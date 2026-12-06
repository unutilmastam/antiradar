#!/usr/bin/env bash
# Uploads backend/ to cPanel over FTPS (docs/SETUP.md §3). Run by the backend workflow from the
# repository root after `composer install --no-dev`. Needs FTP_HOST, FTP_USER, LFTP_PASSWORD,
# FTP_DIR, FTP_VERIFY_CERT; DB_NAME, DB_USER, DB_PASS only for the very first deploy.
#
# Never overwrites the server's .env (its APP_KEY encrypts every device secret) and never
# deletes storage/ or public/downloads/. Migrations are left to cron via storage/deploy/migrate.flag.
set -euo pipefail

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

ftp() {
  lftp -u "$FTP_USER" --env-password "$FTP_HOST" -e "
    set cmd:fail-exit true;
    set ftp:ssl-force true;
    set ftp:ssl-protect-data true;
    set ssl:verify-certificate $FTP_VERIFY_CERT;
    set net:max-retries 3;
    set net:timeout 30;
    $1;
    bye"
}

ftp "mkdir -p -f $FTP_DIR"

# Storage skeleton and the migration flag: added, never mirrored with --delete.
for dir in logs locks snapshots passive crash app deploy; do
  mkdir -p "$work/storage/$dir"
  touch "$work/storage/$dir/.keep"
done
date -u +%FT%TZ > "$work/storage/deploy/migrate.flag"

if ftp "cls -1 $FTP_DIR/.env" > /dev/null 2>&1; then
  echo "Server .env exists: left as it is."
else
  if [ -z "${DB_NAME:-}" ] || [ -z "${DB_USER:-}" ] || [ -z "${DB_PASS:-}" ]; then
    echo "::error::First deploy: no .env on the server and DB_NAME / DB_USER / DB_PASS secrets are missing"
    exit 1
  fi
  echo "First deploy: writing .env with a new APP_KEY and the one-time admin setup code."
  {
    echo "APP_ENV=production"
    echo "APP_DEBUG=false"
    echo "DB_HOST=localhost"
    echo "DB_PORT=3306"
    echo "DB_NAME=$DB_NAME"
    echo "DB_USER=$DB_USER"
    echo "DB_PASS=$DB_PASS"
    echo "APP_KEY=$(head -c 32 /dev/urandom | base64)"
  } > "$work/.env"
  head -c 24 /dev/urandom | od -An -tx1 | tr -d ' \n' > "$work/storage/admin-setup.txt"
  ftp "put -O $FTP_DIR $work/.env"
  ftp "chmod 600 $FTP_DIR/.env" || echo "::warning::chmod 600 .env refused by the FTP server; set it in File Manager"
fi

ftp "mirror -R --no-perms --parallel=4 $work/storage $FTP_DIR/storage"

# cPanel's MultiPHP Manager writes its PHP handler into public/.htaccess (often before the first
# deploy). Our block between the OGOH markers is replaced; every other line on the server is kept.
mkdir -p "$work/htaccess"
if ftp "get $FTP_DIR/public/.htaccess -o $work/htaccess/server" > /dev/null 2>&1; then
  awk '/^# OGOH-BEGIN/ { skip = 1 } !skip { print } /^# OGOH-END/ { skip = 0 }' \
    "$work/htaccess/server" | sed '/./,$!d' > "$work/htaccess/rest"
else
  : > "$work/htaccess/rest"
fi
{
  cat backend/public/.htaccess
  echo
  cat "$work/htaccess/rest"
} > "$work/htaccess/.htaccess"
ftp "mkdir -p -f $FTP_DIR/public; put $work/htaccess/.htaccess -o $FTP_DIR/public/.htaccess"

# Code: mirrored with --delete, except what lives only on the server (regexes are anchored to
# backend/, so vendor/ packages with their own tests/ or storage/ folders are not touched).
excludes="--exclude ^\\.env --exclude ^storage/ --exclude ^tests/ --exclude ^tools/"
excludes+=" --exclude ^public/downloads/ --exclude ^public/\\.well-known/ --exclude ^public/\\.htaccess\$"
excludes+=" --exclude ^\\.phpunit --exclude ^phpunit\\.xml\$ --exclude ^phpcs\\.xml\$ --exclude ^phpstan\\.neon\$"
excludes+=" --exclude-glob error_log --exclude-glob .user.ini --exclude-glob php.ini"
ftp "mirror -R --delete --no-perms --parallel=4 $excludes backend $FTP_DIR"

echo "Uploaded. The next cron minute applies migrations (storage/logs/cron.log: migrate: ...)."

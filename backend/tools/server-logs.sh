#!/usr/bin/env bash
# Prints the tail of the server's cron and PHP error logs after a deploy, so problems can be read
# in the Actions log instead of the cPanel File Manager. Secret values are masked by Actions.
# Needs FTP_HOST, FTP_USER, LFTP_PASSWORD, FTP_DIR, FTP_VERIFY_CERT.
set -uo pipefail

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

fetch() {
  lftp -u "$FTP_USER" --env-password "$FTP_HOST" -e "
    set ftp:ssl-force true;
    set ftp:ssl-protect-data true;
    set ssl:verify-certificate $FTP_VERIFY_CERT;
    set net:max-retries 2;
    set net:timeout 20;
    get $FTP_DIR/$1 -o $work/out;
    bye" > /dev/null 2>&1
}

for file in storage/logs/cron-heartbeat.txt storage/logs/cron.log public/error_log storage/deploy/migrate.flag; do
  rm -f "$work/out"
  echo "::group::$file"
  if fetch "$file" && [ -f "$work/out" ]; then
    tail -n 40 "$work/out"
  else
    echo "(no file)"
  fi
  echo "::endgroup::"
done
exit 0

#!/usr/bin/env bash
# Publishes a signed release APK for in-app updates (docs/SETUP.md §4.1, docs/04 §3.8).
# Usage: publish-apk.sh <apk> <version_code> <version_name>
# Needs FTP_HOST, FTP_USER, LFTP_PASSWORD, FTP_DIR, FTP_VERIFY_CERT, API_URL.
#
# Order matters: the APK goes up first and latest.json is swapped in by rename, so a client never
# sees a URL that is not there yet. The previous APK is kept for clients mid-download; older ones go.
set -euo pipefail

apk=$1
code=$2
name=$3
file="ogoh-$name.apk"
downloads="$FTP_DIR/public/downloads"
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

sha=$(sha256sum "$apk" | cut -d' ' -f1)
jq -n --argjson code "$code" --arg name "$name" --arg url "${API_URL%/}/downloads/$file" --arg sha "$sha" \
  '{version_code: $code, version_name: $name, url: $url, sha256: $sha, notes_uz: "", notes_ru: ""}' \
  > "$work/latest.json"

previous=""
if ftp "get $FTP_DIR/storage/app/latest.json -o $work/old.json" > /dev/null 2>&1; then
  previous=$(jq -r '.url // ""' "$work/old.json" 2> /dev/null | sed 's#.*/##')
fi

cp "$apk" "$work/$file"
ftp "mkdir -p -f $downloads; mkdir -p -f $FTP_DIR/storage/app; put -O $downloads $work/$file"
ftp "put $work/latest.json -o $FTP_DIR/storage/app/latest.json.tmp; mv $FTP_DIR/storage/app/latest.json.tmp $FTP_DIR/storage/app/latest.json"

for old in $(ftp "cls -1 $downloads/" 2> /dev/null | sed 's#.*/##' | grep -E '^ogoh-.*\.apk$' || true); do
  if [ "$old" != "$file" ] && [ "$old" != "$previous" ]; then
    ftp "rm $downloads/$old" || echo "::warning::could not remove $old"
  fi
done

echo "Published $file (version_code $code, sha256 $sha)."

#!/usr/bin/env sh
# Regenerates the icon enum. To add a Lucide icon: copy its SVG from lucide-static into
# tools/icons/lucide/ (keep the file name), then run this script and commit both.
set -eu
here=$(cd "$(dirname "$0")" && pwd)
python3 "$here/convert.py" \
  "$here/../../android/core/designsystem/src/main/kotlin/uz/itcode/ogoh/core/designsystem/icon/OgohIcon.kt"

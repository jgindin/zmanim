#!/usr/bin/env bash
# Copyright (c) 2026. Jay R. Gindin
# Puts a wrapper in place of the SDK's adb, on CI only. The wrapper passes every command through, except
#  `adb [-s serial] install ...`, which it makes push the APK before installing it (--no-streaming) and gives up on
#  after two minutes, trying again up to three times. A streamed install on the API 24 emulator sometimes never
#  finishes, and the Android test engine waits for it with no time limit: it ignores both the install time limit and
#  the install options that the Android Gradle plugin hands it (it reads them under other names). Each install
#  attempt is logged to the file given as the argument.
# Usage: wrap-adb-install.sh <log file>
set -euo pipefail
log=$(realpath -m "${1:?log file}")
mkdir -p "$(dirname "$log")"
adb=$(command -v adb)
[ -e "$adb.real" ] || mv "$adb" "$adb.real"
{ echo '#!/bin/bash'; echo 'PATH=${PATH:-/usr/bin:/bin}'; echo "log='$log'"; cat <<'WRAPPER'
real="${BASH_SOURCE[0]}.real"
args=("$@")
i=0
while [ $i -lt ${#args[@]} ]; do
  case "${args[$i]}" in
    -s|-H|-P|-L|-t) i=$((i + 2)) ;;
    -*) i=$((i + 1)) ;;
    *) break ;;
  esac
done
case "${args[$i]:-}" in
  install|install-multiple) ;;
  *) exec "$real" "$@" ;;
esac
args=("${args[@]:0:$((i + 1))}" --no-streaming "${args[@]:$((i + 1))}")
for attempt in 1 2 3; do
  start=$(date +%s)
  status=0
  timeout 120 "$real" "${args[@]}" || status=$?
  echo "$(date -u +%T) attempt $attempt exit $status after $(( $(date +%s) - start ))s: ${args[*]}" >> "$log"
  [ $status -ne 124 ] && exit $status
done
exit $status
WRAPPER
} > "$adb"
chmod +x "$adb"
echo "adb at $adb now pushes APKs and gives up on stuck installs"

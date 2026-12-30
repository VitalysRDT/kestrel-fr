#!/bin/bash
# Appareil de développement connecté, données de test uniquement.
set -euo pipefail
cd "$(dirname "$0")/.."
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
node tools/fake-bridge.mjs &
server=$!
cleanup() {
  kill "$server" 2>/dev/null || true
  if [[ "${one:-}" = yes ]]; then adb reverse --remove tcp:18914; fi
  if [[ "${two:-}" = yes ]]; then adb reverse --remove tcp:18915; fi
}
trap cleanup EXIT
adb reverse --no-rebind tcp:18914 tcp:18914
one=yes
adb reverse --no-rebind tcp:18915 tcp:18915
two=yes
sleep 1
kill -0 "$server"
report=$(mktemp)
trap 'cleanup; rm -f "$report"' EXIT
adb shell am instrument -w -e fixture yes fr.altorbe.kestrel.debug.test/androidx.test.runner.AndroidJUnitRunner | tee "$report"
grep -Eq '^OK \([1-9][0-9]* tests?\)' "$report"

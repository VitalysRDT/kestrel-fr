#!/bin/bash
# Installation locale par l'administrateur du dépôt, dans sa session macOS.
set -euo pipefail
umask 077
cd "$(dirname "$0")"
label=fr.altorbe.kestrel.releases
state="$HOME/Library/Application Support/Altorbe/Kestrel-Releases"
logs="$HOME/Library/Logs/Kestrel-Releases"
plist="$HOME/Library/LaunchAgents/$label.plist"
export JAVA_HOME="${JAVA_HOME:-$(/usr/libexec/java_home -v 21 -a arm64)}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/build-tools/36.0.0:$HOME/.cargo/bin:/opt/homebrew/bin:/usr/local/bin:/usr/bin:/bin:/usr/sbin:/sbin"
for cmd in gh java keytool apksigner aapt xcodegen xcodebuild rustup git node python3; do command -v "$cmd" >/dev/null; done
test "$(gh api user --jq .id)" = 36591060
test -s "$HOME/Library/Application Support/Altorbe/Kestrel-Android/release.p12"
security find-generic-password -a Kestrel -s fr.altorbe.kestrel.android.signing >/dev/null 2>&1
mkdir -p "$state" "$logs" "$(dirname "$plist")"
domain="gui/$(id -u)"
if launchctl print "$domain/$label" >/dev/null 2>&1; then
    if launchctl print "$domain/$label" | grep -q 'state = running'; then echo "Traitement en cours, réessayez plus tard." >&2; exit 1; fi
    launchctl bootout "$domain/$label"
fi
install -m 600 agent.py notes.md "$state/"
/usr/bin/python3 - "$label" "$state" "$logs" "$plist" <<'PY'
import os,plistlib,sys
label,state,logs,plist=sys.argv[1:]
env={k:os.environ[k] for k in ('HOME','JAVA_HOME','ANDROID_HOME','PATH')}
env.update(LANG='en_US.UTF-8',GH_PROMPT_DISABLED='1',GIT_TERMINAL_PROMPT='0')
with open(plist,'wb') as f:
    plistlib.dump(dict(Label=label,ProgramArguments=['/usr/bin/python3',state+'/agent.py','run'],
        WorkingDirectory=state,RunAtLoad=True,StartInterval=60,ProcessType='Background',
        EnvironmentVariables=env,StandardOutPath=logs+'/agent.log',
        StandardErrorPath=logs+'/errors.log',Umask=0o077),f)
PY
plutil -lint "$plist"
/usr/bin/python3 "$state/agent.py" init
launchctl bootstrap "$domain" "$plist"
echo "Agent chargé : $label"

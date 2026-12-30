#!/bin/bash
# Kestrel FR. À lancer après prepare.sh, aucune identité de signature privée.
set -euo pipefail
cd "$(dirname "$0")/.."
root="$PWD"
src="$root/build/TestFlight/src"
dest="$root/build/packages/Kestrel-FR-iOS-VPN.ipa"
mkdir -p "$root/build/packages"
xcodebuild -project "$src/MobileDive.xcodeproj" -scheme MobileDive -configuration Release \
    -destination 'generic/platform=iOS' -derivedDataPath "$root/build/ipa-full" \
    CODE_SIGNING_ALLOWED=NO AppIdentifierPrefix=KESTRELIPA. build >build/full.log 2>&1 || {
        grep -F 'error:' build/full.log | tail -20
        exit 1
    }
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
app="$tmp/Payload/Kestrel.app"
mkdir -p "$tmp/Payload"
ditto --noextattr --norsrc build/ipa-full/Build/Products/Release-iphoneos/MobileDive.app "$app"
route="$app/PlugIns/MobileDiveRoute.appex"
control="$app/PlugIns/DiveControls.appex"
python3 - "$tmp" "$src" <<'PY'
import pathlib,plistlib,sys
tmp,src=map(pathlib.Path,sys.argv[1:])
app=tmp/'Payload/Kestrel.app'
for sub, suffix in [('', ''),('PlugIns/DiveControls.appex','.Controls'),('PlugIns/MobileDiveRoute.appex','.route')]:
    info=plistlib.loads((app/sub/'Info.plist').read_bytes())
    assert info['CFBundleIdentifier']=='fr.altorbe.kestreloriginal'+suffix
assert not list(app.rglob('*.mobileprovision'))
base='KESTRELIPA.fr.altorbe.kestreloriginal'
network=plistlib.loads((src/'Flight.entitlements').read_bytes())
(tmp/'App.plist').write_bytes(plistlib.dumps(dict(network, **{'keychain-access-groups':[base, base+'.Controls']})))
(tmp/'Controls.plist').write_bytes(plistlib.dumps({'keychain-access-groups':[base+'.Controls']}))
PY
strip -S "$app/MobileDive" "$control/DiveControls" "$route/MobileDiveRoute"
for item in "$app"/Frameworks/*; do codesign -fs - "$item"; done
codesign -fs - --entitlements "$src/Flight.entitlements" "$route"
codesign -fs - --entitlements "$tmp/Controls.plist" "$control"
codesign -fs - --entitlements "$tmp/App.plist" "$app"
codesign --verify --deep --strict "$app"
if grep -rqaF "$HOME/" "$app"; then echo "Chemin personnel détecté" >&2; exit 1; fi
(cd "$tmp" && COPYFILE_DISABLE=1 zip -qryX full.ipa Payload)
unzip -tq "$tmp/full.ipa"
mv "$tmp/full.ipa" "$dest"

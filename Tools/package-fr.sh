#!/bin/bash
# Paquets publics sans identité de développement personnelle.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build/packages
case "${1:-}" in
  mac)
    KESTREL_FR_PACKAGE=1 RELEASE=1 bash Mac/Tools/bundle.sh
    app="Mac/build/Kestrel.app"
    codesign --verify --deep --strict "$app"
    test "$(plutil -extract KestrelUpdates raw "$app/Contents/Info.plist")" = false
    if grep -rqaF "$HOME/" "$app/Contents/MacOS/Kestrel" "$app/Contents/Resources"; then echo 'Chemin personnel trouvé' >&2; exit 1; fi
    stage=$(mktemp -d)
    trap 'rm -rf "$stage"' EXIT
    ditto --norsrc --noextattr "$app" "$stage/Kestrel FR.app"
    ln -s /Applications "$stage/Applications"
    cp Docs/Installation.md "$stage/Installation.txt"
    dmg=build/packages/Kestrel-FR-Mac.dmg
    hdiutil create -quiet -ov -volname 'Kestrel FR' -srcfolder "$stage" -fs HFS+ -format ULFO "$dmg"
    hdiutil verify -quiet "$dmg"
    ;;
  ios)
    IPA=1 bash Tools/personal.sh
    dest=build/packages/Kestrel-FR-iOS.ipa
    cp build/Kestrel.ipa "$dest"
    unzip -tq "$dest"
    python3 - "$dest" <<'PY'
import plistlib,sys,zipfile
with zipfile.ZipFile(sys.argv[1]) as z:
    assert not any(name.endswith(('.mobileprovision','.p12','.p8','.mobiledevicepairing')) for name in z.namelist())
    assert not any("MobileDiveRoute.appex" in name for name in z.namelist()), "Extension VPN dans la variante standard"
    for sub,suffix in [('', ''),('PlugIns/DiveControls.appex/', '.Controls')]:
        info=plistlib.loads(z.read('Payload/Kestrel.app/'+sub+'Info.plist'))
        assert info['CFBundleIdentifier']=='fr.altorbe.kestreloriginal'+suffix
PY
    bash Tools/ios-full.sh
    ;;
  *) echo 'Usage: bash Tools/package-fr.sh mac|ios' >&2; exit 2;;
esac

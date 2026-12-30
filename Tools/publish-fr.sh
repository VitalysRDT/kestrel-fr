#!/usr/bin/env bash
# Kestrel FR. Publication de secours depuis le Mac de maintenance.
# Attend exclusivement les paquets issus du commit demandé, dans le dossier courant.
set -euo pipefail
: "${GITHUB_SHA:?}" "${GITHUB_RUN_NUMBER:?}" "${GITHUB_REF:?}" "${GH_REPO:?}"
[[ "$GITHUB_SHA" =~ ^[a-f0-9]{40}$ && "$GITHUB_RUN_NUMBER" =~ ^[0-9]+$ ]]
tag="build-${GITHUB_RUN_NUMBER}-${GITHUB_SHA:0:10}"
apk=Kestrel-FR-Android.apk
flags=()
if [[ "$GITHUB_REF" != refs/heads/main ]]; then
  flags+=(--prerelease --latest=false)
  apk=Kestrel-FR-Android-preview.apk
elif [[ "$(gh api "repos/$GH_REPO/commits/main" --jq .sha)" != "$GITHUB_SHA" ]]; then
  flags+=(--latest=false)
else
  flags+=(--latest)
fi
files=("$apk" Kestrel-FR-Mac.dmg Kestrel-FR-iOS.ipa Kestrel-FR-iOS-VPN.ipa)
for file in "${files[@]}"; do test -s "$file" && test ! -L "$file" || exit 1; done
shasum -a 256 "${files[@]}" > SHA256SUMS.txt
notes=$(mktemp)
trap 'rm -f "$notes"' EXIT
cat > "$notes" <<END
Kestrel FR · interface française · commit $GITHUB_SHA

| Appareil | Fichier | Installation |
|---|---|---|
| Android 12+ | $apk | APK signé |
| Mac Apple Silicon, macOS 26+ | Kestrel-FR-Mac.dmg | Glisser dans Applications. Signature ad hoc sans notarisation Apple. |
| iPhone et iPad, système 27+ | Kestrel-FR-iOS.ipa | À signer avec son compte Apple. Utilise le VPN externe Clash Mi. |
| iPhone et iPad, système 27+ | Kestrel-FR-iOS-VPN.ipa | Variante complète avec VPN intégré. À signer avec les droits Network Extensions. |

[Guide d’installation](https://github.com/$GH_REPO/blob/$GITHUB_SHA/Docs/Installation.md) · [Confidentialité](https://github.com/$GH_REPO/blob/$GITHUB_SHA/PRIVACY.md)
END
if [[ "$GITHUB_REF" != refs/heads/main ]]; then echo 'Android : signature temporaire, application de test distincte.' >> "$notes"; fi
if [[ "${GITHUB_ACTIONS:-}" != true ]]; then echo 'Paquets compilés et vérifiés sur le Mac de maintenance.' >> "$notes"; fi
if gh release view "$tag" >/dev/null 2>&1; then
    echo "Release déjà publiée : $tag"
else
    gh release create "$tag" --target "$GITHUB_SHA" --title "Kestrel FR · build $GITHUB_RUN_NUMBER" --notes-file "$notes" "${flags[@]}" "${files[@]}" SHA256SUMS.txt
fi

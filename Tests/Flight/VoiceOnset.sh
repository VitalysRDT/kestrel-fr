#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
work=$(mktemp -d "${TMPDIR:-/tmp}/flight-onset.XXXXXX")
trap 'rm -r "$work"' EXIT
swiftc -parse-as-library iOS/Voice/Sources/DiveVoice/VoiceOnset.swift Tests/Flight/VoiceOnsetChecks.swift -o "$work/test"
"$work/test"

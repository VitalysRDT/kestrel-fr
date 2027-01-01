#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
work=$(mktemp -d "${TMPDIR:-/tmp}/flight-speech.XXXXXX")
trap 'rm -r "$work"' EXIT
swiftc -parse-as-library iOS/App/VoiceGemini.swift Tests/Flight/GeminiSpeech.swift -o "$work/test"
"$work/test"

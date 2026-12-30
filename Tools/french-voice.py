"""Prepare the optional local Siwis payload from pinned Kestrel resources."""
import hashlib, pathlib, re, sys
root = pathlib.Path.home() / 'Library/Application Support/Kestrel/Voices'
manifest = pathlib.Path('iOS/Voice/Sources/DiveVoice/VoiceFiles.swift').read_text()
target = pathlib.Path(sys.argv[1]) / 'Siwis.voicepack'
files = re.findall(r'Item\(path: "(paradee-8m-coreml/[^"]+)", size: (\d+),\s+sha256: "([a-f0-9]+)"', manifest)
if not files:
    raise ValueError('Missing voice manifest')
payload = bytearray()
for path, size, digest in files:
    source = root / path
    if not source.is_file():
        print('Siwis will be downloaded by Kestrel at first use.')
        sys.exit(0)
    data = source.read_bytes()
    if len(data) != int(size) or hashlib.sha256(data).hexdigest() != digest:
        raise ValueError('Invalid voice asset: '+path)
    payload.extend(data)
target.write_bytes(payload)
print(f'Siwis: {len(files)} verified resources, {len(payload)} bytes')

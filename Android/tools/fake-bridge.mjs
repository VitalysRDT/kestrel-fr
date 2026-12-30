// Isolated loopback fixture, no AI, no credentials, no file from the real bridge.
import { serve } from '../../Bridge/mac.mjs'
import { pairedDevices } from '../../Bridge/devices.mjs'
import { randomBytes } from 'node:crypto'
import { mkdtempSync, rmSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { createServer } from 'node:net'
const dir = mkdtempSync(join(tmpdir(), 'kestrel-android-'))
const devices = pairedDevices(dir)
const face = randomBytes(32)
const bridge = serve(face, {codex: {
  choices: async () => [{id: 'fiction'}],
  async *plan({messages}) {
    if (messages[0].text !== 'Bonjour') throw Error('service')
    yield 'Bonjour '
    yield 'Nantes !'
  }
}}, {devices})
bridge.listen(18914, '127.0.0.1')
const codes = createServer(s => s.end('mobiledive://mac?h=127.0.0.1&p=18914&k=' + devices.code().key + '&i=' + face.toString('base64url') + '\n'))
codes.listen(18915, '127.0.0.1')
function stop() { bridge.close(); codes.close(); rmSync(dir, { recursive: true }); process.exit() }
process.on('SIGTERM', stop)
setTimeout(stop, 180000)

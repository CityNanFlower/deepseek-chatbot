// Capture Web narrow-screen screenshots via headless Chrome CDP (Node >= 22, no deps).
// Viewport matches the App emulator: 1080x2400 px at density 2.625 (411.43 CSS px).
// Usage: node parity_web.mjs [outDir] [url]
import { spawn, spawnSync } from 'node:child_process'
import { writeFileSync, mkdirSync, openSync } from 'node:fs'
import path from 'node:path'

const CHROME = process.env.CHROME_PATH || 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe'
const OUT = process.argv[2] || 'tmp/parity'
const URL_BASE = process.argv[3] || 'http://127.0.0.1:8090/'
const DSF = 2.625
const WIDTH = 1080 / DSF
const HEIGHT = 2400 / DSF
// 9222 被用户 Edge 占用（IPv4），改用空闲端口
const PORT = 9333

const SETTINGS = {
  // 占位 key：Web 无 key 首启会自动打开设置页（App.tsx ensureApiKey），对照欢迎页需要绕过
  'chat-demo:api-key': 'sk-parity-placeholder-not-a-real-key',
  'chat-demo:locale': 'zh-CN',
  'chat-demo:font-size-follow-system': 'true',
  'chat-demo:show-mode-selector': 'true',
}

mkdirSync(OUT, { recursive: true })
const chromeLog = openSync(path.join(OUT, 'chrome.log'), 'w')
const chrome = spawn(CHROME, [
  '--headless=new',
  `--remote-debugging-port=${PORT}`,
  `--user-data-dir=${path.join(OUT, 'chrome-profile')}`,
  '--no-first-run',
  '--no-default-browser-check',
  '--hide-scrollbars',
  'about:blank',
], { stdio: ['ignore', 'ignore', chromeLog] })

const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

async function debuggerUrl() {
  for (let i = 0; i < 60; i++) {
    for (const host of ['127.0.0.1', '[::1]']) {
      try {
        const res = await fetch(`http://${host}:${PORT}/json/version`)
        const json = await res.json()
        if (json.webSocketDebuggerUrl) {
          return json.webSocketDebuggerUrl.replace('://localhost:', '://127.0.0.1:')
        }
      } catch { /* retry */ }
    }
    await sleep(250)
  }
  throw new Error('chrome devtools endpoint not reachable (see chrome.log)')
}

class Cdp {
  constructor(ws) {
    this.ws = ws
    this.id = 0
    this.pending = new Map()
    ws.addEventListener('message', (ev) => {
      const msg = JSON.parse(ev.data)
      if (msg.id && this.pending.has(msg.id)) {
        const { resolve, reject } = this.pending.get(msg.id)
        this.pending.delete(msg.id)
        if (msg.error) reject(new Error(JSON.stringify(msg.error)))
        else resolve(msg.result)
      }
    })
  }
  send(method, params = {}, sessionId) {
    const id = ++this.id
    this.ws.send(JSON.stringify({ id, method, params, sessionId }))
    return new Promise((resolve, reject) => this.pending.set(id, { resolve, reject }))
  }
}

try {
  const ws = new WebSocket(await debuggerUrl())
  await new Promise((res, rej) => {
    ws.addEventListener('open', res)
    ws.addEventListener('error', rej)
  })
  const cdp = new Cdp(ws)
  const { targetId } = await cdp.send('Target.createTarget', { url: 'about:blank' })
  const { sessionId } = await cdp.send('Target.attachToTarget', { targetId, flatten: true })
  const S = (m, p) => cdp.send(m, p, sessionId)

  await S('Page.enable')
  await S('Emulation.setDeviceMetricsOverride', {
    width: Math.round(WIDTH),
    height: Math.round(HEIGHT),
    deviceScaleFactor: DSF,
    mobile: true,
  })
  await S('Emulation.setTouchEmulationEnabled', { enabled: true })
  await S('Page.navigate', { url: URL_BASE })

  async function waitReady() {
    for (let i = 0; i < 100; i++) {
      const { result } = await S('Runtime.evaluate', {
        expression: `document.readyState === 'complete' && !!document.querySelector('#root')?.children.length`,
        returnByValue: true,
      })
      if (result.value === true) return
      await sleep(300)
    }
    throw new Error('web app did not mount')
  }

  await waitReady()
  for (const theme of ['light', 'dark']) {
    const expr = `(() => {
      localStorage.clear();
      const s = ${JSON.stringify(SETTINGS)};
      s['chat-demo:theme-preference'] = '${theme}';
      for (const [k, v] of Object.entries(s)) localStorage.setItem(k, v);
    })()`
    await S('Runtime.evaluate', { expression: expr })
    await S('Page.reload')
    await waitReady()
    await S('Runtime.evaluate', {
      expression: 'document.fonts.ready.then(() => new Promise((r) => setTimeout(r, 700)))',
      awaitPromise: true,
    })
    const { data } = await S('Page.captureScreenshot', { format: 'png' })
    const file = path.join(OUT, `web-welcome-${theme}.png`)
    writeFileSync(file, Buffer.from(data, 'base64'))
    console.log('captured', file)
  }
  await cdp.send('Target.closeTarget', { targetId })
  ws.close()
} finally {
  spawnSync('taskkill', ['/pid', String(chrome.pid), '/T', '/F'], { stdio: 'ignore' })
}
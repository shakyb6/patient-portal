import assert from 'node:assert/strict'
import { spawn } from 'node:child_process'
import { existsSync, mkdtempSync, readFileSync, rmSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { setTimeout as delay } from 'node:timers/promises'

const browser = process.env.CHROME_BIN ?? [
  'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
  'C:/Program Files/Google/Chrome/Application/chrome.exe',
  '/usr/bin/chromium',
  '/usr/bin/google-chrome',
].find(existsSync)

export async function until(check, description) {
  for (let attempt = 0; attempt < 200; attempt++) {
    const result = await check()
    if (result) return result
    await delay(50)
  }
  throw new Error(`Timed out waiting for ${description}`)
}

async function connectBrowser(profile) {
  const debuggerUrl = await until(async () => {
    try {
      const port = readFileSync(join(profile, 'DevToolsActivePort'), 'utf8').split('\n')[0].trim()
      const targets = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json()
      return targets.find((target) => target.type === 'page')?.webSocketDebuggerUrl
    } catch {
      return undefined
    }
  }, 'Chromium debugging endpoint')
  const socket = new WebSocket(debuggerUrl)
  await new Promise((resolve, reject) => {
    socket.addEventListener('open', resolve, { once: true })
    socket.addEventListener('error', reject, { once: true })
  })
  let requestId = 0
  const pending = new Map()
  socket.addEventListener('message', ({ data }) => {
    const { id, result, error } = JSON.parse(data)
    const callbacks = pending.get(id)
    if (!callbacks) return
    pending.delete(id)
    if (error) callbacks.reject(new Error(error.message))
    else callbacks.resolve(result)
  })
  function send(method, params = {}) {
    return new Promise((resolve, reject) => {
      const id = ++requestId
      pending.set(id, { resolve, reject })
      socket.send(JSON.stringify({ id, method, params }))
    })
  }
  return {
    send,
    close: () => socket.close(),
    async evaluate(expression) {
      const result = await send('Runtime.evaluate', { expression, returnByValue: true })
      if (result.exceptionDetails) throw new Error(result.result.description ?? result.exceptionDetails.text)
      return result.result.value
    },
  }
}

export async function openBrowser() {
  assert.ok(browser, 'Set CHROME_BIN to a Chromium browser executable')
  const profile = mkdtempSync(join(tmpdir(), 'portal-browser-'))
  let child
  let page

  async function close() {
    page?.close()
    if (child?.exitCode === null && child.signalCode === null && child.pid) {
      const exited = new Promise((resolve) => child.once('exit', resolve))
      child.kill()
      await exited
    }
    rmSync(profile, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 })
  }

  try {
    child = spawn(browser, [
      '--headless=new', '--no-first-run', '--no-default-browser-check', '--remote-debugging-port=0',
      '--user-data-dir=' + profile, 'about:blank',
    ], { windowsHide: true, stdio: 'ignore' })
    const failed = new Promise((_, reject) => child.once('error', reject))
    page = await Promise.race([connectBrowser(profile), failed])
    return { ...page, close }
  } catch (error) {
    await close()
    throw error
  }
}

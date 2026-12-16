import assert from 'node:assert/strict'
import { test } from 'node:test'
import react from '@vitejs/plugin-react'
import { createServer } from 'vite'
import { openBrowser, until } from './browser.mjs'

const key = 'patient-portal.accessToken'
const storedToken = `sessionStorage.getItem(${JSON.stringify(key)})`
const patient = { accountId: 'patient-account', holderType: 'PATIENT', holderId: 'patient', roles: ['PATIENT'] }

function token(expiresIn = 900) {
  const encode = (value) => Buffer.from(JSON.stringify(value)).toString('base64url')
  return `${encode({ alg: 'HS256' })}.${encode({ exp: Math.floor(Date.now() / 1000) + expiresIn })}.fixture`
}

function deferred() {
  let resolve
  const promise = new Promise((done) => { resolve = done })
  return { promise, resolve }
}

test('tab authentication survives reload and enforces role, expiry, logout, and 401', { timeout: 60_000 }, async () => {
  let issuedToken = token()
  let roles = patient.roles
  let meStatus = 200
  let resourceStatus = 200
  let gate
  const meCalls = []
  const server = await createServer({
    configFile: false,
    server: { host: '127.0.0.1', port: 0 },
    plugins: [react(), {
      name: 'auth-fixtures',
      configureServer(vite) {
        vite.middlewares.use(async (request, response, next) => {
          if (!request.url?.startsWith('/api/')) return next()
          let status = 200
          let data = []
          if (request.url === '/api/auth/login') {
            data = { accessToken: issuedToken, tokenType: 'Bearer', expiresIn: 900 }
          } else if (request.url === '/api/auth/me') {
            meCalls.push(request.headers.authorization)
            const wait = gate
            if (wait) await wait.promise
            status = request.headers.authorization === `Bearer ${issuedToken}` ? meStatus : 401
            data = { ...patient, roles }
          } else {
            status = resourceStatus
            if (request.url === '/api/patient/profile') data = { fullName: 'Synthetic Patient' }
            if (request.url.startsWith('/api/patient/notifications')) data = { items: [], totalItems: 0 }
          }
          response.writeHead(status, { 'Content-Type': 'application/json' })
          response.end(JSON.stringify(data))
        })
      },
    }],
  })
  let page
  try {
    await server.listen()
    const origin = `http://127.0.0.1:${server.httpServer.address().port}`
    page = await openBrowser()
    const navigate = (path) => page.send('Page.navigate', { url: origin + path })
    const heading = (text) => until(() => page.evaluate(
      `document.querySelector('h1')?.textContent === ${JSON.stringify(text)}`), text)
    const pathIs = (path) => until(() => page.evaluate(`location.pathname === ${JSON.stringify(path)}`), path)
    const submit = () => page.evaluate(`document.querySelector('#email').value = 'synthetic@example.test';
      document.querySelector('#password').value = 'fixture'; document.querySelector('[type=submit]').click()`)

    await navigate('/login/staff')
    await heading('Staff sign-in')
    await submit()
    await until(() => page.evaluate('document.querySelector("[role=alert]")?.textContent.includes("cannot sign in")'), 'wrong portal rejection')
    assert.equal(await page.evaluate(storedToken), null)

    await navigate('/login/patient')
    await heading('Patient sign-in')
    await submit()
    await heading('Welcome, Synthetic Patient')
    assert.equal(await page.evaluate(storedToken), issuedToken)
    assert.equal(await page.evaluate('localStorage.length'), 0)

    gate = deferred()
    const callsBeforeReload = meCalls.length
    await page.send('Page.reload')
    await until(() => meCalls.length > callsBeforeReload, 'startup request to /auth/me')
    await until(() => page.evaluate('document.body.textContent.includes("Restoring your session")'), 'restoration status')
    assert.equal(await page.evaluate('location.pathname'), '/patient')
    assert.equal(await page.evaluate('document.querySelector("form")'), null)
    assert.equal(meCalls.at(-1), `Bearer ${issuedToken}`)
    gate.resolve()
    gate = undefined
    await heading('Welcome, Synthetic Patient')

    roles = ['OFFICE_STAFF']
    await page.send('Page.reload')
    await heading('Access denied')
    assert.equal(await page.evaluate(storedToken), issuedToken)
    roles = patient.roles
    await page.send('Page.reload')
    await heading('Welcome, Synthetic Patient')

    await page.evaluate('[...document.querySelectorAll("button")].find(button => button.textContent === "Sign out").click()')
    await pathIs('/login/patient')
    assert.equal(await page.evaluate(storedToken), null)
    await page.send('Page.reload')
    await heading('Patient sign-in')

    await page.evaluate(`sessionStorage.setItem(${JSON.stringify(key)}, ${JSON.stringify(token(-1))})`)
    const beforeExpired = meCalls.length
    await navigate('/patient')
    await heading('Patient sign-in')
    assert.equal(await page.evaluate(storedToken), null)
    assert.equal(meCalls.length, beforeExpired)

    await page.evaluate(`sessionStorage.setItem(${JSON.stringify(key)}, ${JSON.stringify(issuedToken)})`)
    meStatus = 401
    await navigate('/patient')
    await heading('Patient sign-in')
    assert.equal(await page.evaluate(storedToken), null)

    meStatus = 503
    await page.evaluate(`sessionStorage.setItem(${JSON.stringify(key)}, ${JSON.stringify(issuedToken)})`)
    await navigate('/patient')
    await until(() => page.evaluate('document.querySelector("[role=alert]")?.textContent.includes("Could not verify")'), 'temporary restoration failure')
    assert.equal(await page.evaluate('location.pathname'), '/patient')
    assert.equal(await page.evaluate(storedToken), issuedToken)
    meStatus = 200
    await page.evaluate('[...document.querySelectorAll("button")].find(button => button.textContent === "Try again").click()')
    await heading('Welcome, Synthetic Patient')

    resourceStatus = 403
    await navigate('/patient/profile')
    await until(() => page.evaluate('document.body.textContent.includes("Access denied")'), 'protected request denied')
    assert.equal(await page.evaluate(storedToken), issuedToken)
    resourceStatus = 401
    await page.send('Page.reload')
    await heading('Patient sign-in')
    assert.equal(await page.evaluate(storedToken), null)

    resourceStatus = 200
    issuedToken = token(8)
    await page.evaluate(`sessionStorage.setItem(${JSON.stringify(key)}, ${JSON.stringify(issuedToken)})`)
    await navigate('/patient')
    await heading('Welcome, Synthetic Patient')
    await heading('Patient sign-in')
    assert.equal(await page.evaluate(storedToken), null)
    assert.match(await page.evaluate('document.querySelector("[role=status]").textContent'), /session expired/)
  } finally {
    gate?.resolve()
    await page?.close()
    await server.close()
  }
})

import assert from 'node:assert/strict'
import { test } from 'node:test'
import { preview } from 'vite'
import { openBrowser, until } from './browser.mjs'

const patientBase = '/api/patient/appointments'
const staffBase = '/api/staff/appointments'
const notificationPath = '/api/patient/notifications'
const revision = '2026-12-15T09:00:00'
const replacementRevision = '2026-12-15T09:10:00'
const slot = {
  startTime: '2027-01-08T09:00:00', endTime: '2027-01-08T09:30:00', facilityName: 'Demo Clinic',
  doctorName: 'Synthetic Doctor', roomName: 'Room 1',
}
const proposal = { ...slot, holdExpiresAt: new Date(Date.now() + 600_000).toISOString() }
const booking = { appointmentNumber: 'BOOK-001', confirmedAt: revision, slot }
const intake = { visitType: 'CONSULTATION', reasonForVisit: 'Synthetic checkup', symptoms: null, symptomDuration: null }
const confirmed = { appointmentId: 'original', requestReference: 'REQ-001', updatedAt: revision, intake,
  visitType: 'CONSULTATION', status: 'CONFIRMED', booking, validationErrors: [] }
const offered = { ...confirmed, appointmentId: 'replacement', requestReference: 'REQ-002', updatedAt: replacementRevision,
  status: 'AWAITING_PATIENT_RESPONSE', proposal, booking: undefined }
const expired = { ...offered, appointmentId: 'expired', proposal: { ...slot, holdExpiresAt: '2024-01-01T00:00:00Z' } }
const draft = {
  appointmentId: 'draft', status: 'DRAFT', requestReference: null, updatedAt: revision, validationErrors: [],
  canDeleteDraft: true, intake: null, clinicalContext: null, preferences: null, resourceRequirements: null, triageConsent: null,
}
const refreshed = { ...offered, status: 'CONFIRMED', originalAppointmentId: 'original', proposal: undefined,
  booking: { ...booking, appointmentNumber: 'BOOK-002' } }
const staffRecord = {
  ...confirmed, patientName: 'Synthetic Patient', patientId: 'synthetic-' + 'long-identifier-'.repeat(6), submittedAt: revision,
}
const notificationTime = '2026-12-15T07:00:00Z'
const notifications = [
  { notificationId: 'reminder', type: 'APPOINTMENT_REMINDER', title: 'Lab test reminder',
    sourceId: 'original', bookedStart: slot.startTime, createdAt: notificationTime },
  { notificationId: 'rescheduled', type: 'APPOINTMENT_RESCHEDULED', title: 'Appointment rescheduled',
    sourceId: 'original', replacementAppointmentId: 'replacement', bookedStart: slot.startTime, createdAt: notificationTime },
  { notificationId: 'insurance', type: 'INSURANCE_VERIFIED', title: 'Insurance verified',
    sourceId: 'insurance-1', createdAt: notificationTime },
  ...Array.from({ length: 23 }, (_, index) => ({
    notificationId: `confirmation-${index}`, type: 'APPOINTMENT_CONFIRMED', title: 'Appointment confirmed',
    sourceId: 'original', bookedStart: slot.startTime, createdAt: notificationTime,
  })),
]
const token = `fixture.${Buffer.from(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 900 })).toString('base64url')}.fixture`
const baselineRoot = process.env.PORTAL_BASELINE_ROOT

test('patient workflows and staff monitoring preserve actions, revisions, and navigation', { timeout: 90_000 }, async (context) => {
  const calls = []
  let roles = ['PATIENT']
  let swapped = false
  let attended = false
  let draftSaved = draft
  let reminderDays = 7
  let notificationFixture = 'populated'
  let fhirUnavailable = false
  const server = await preview({
    configFile: false,
    root: baselineRoot,
    preview: { host: '127.0.0.1', port: 0 },
    plugins: [{
      name: 'portal-workflow-fixtures',
      configurePreviewServer(vite) {
        vite.middlewares.use(async (request, response, next) => {
          const url = new URL(request.url, 'http://127.0.0.1')
          if (!url.pathname.startsWith('/api/')) return next()
          const chunks = []
          for await (const chunk of request) chunks.push(chunk)
          const body = chunks.length ? JSON.parse(Buffer.concat(chunks).toString()) : undefined
          const { method, headers } = request
          const path = url.pathname
          calls.push({ method, path, query: url.searchParams, body, accept: headers.accept })
          let status = 200
          let data
          if (path === '/api/auth/login') {
            data = { accessToken: token, tokenType: 'Bearer', expiresIn: 900 }
          } else if (headers.authorization !== `Bearer ${token}`) {
            status = 401
          } else if (path === '/api/auth/me') {
            data = { accountId: 'demo', holderId: 'demo', holderType: roles.includes('PATIENT') ? 'PATIENT' : 'STAFF', roles }
          } else if (path === '/api/patient/profile') {
            data = { fullName: 'Synthetic Patient' }
          } else if (path === '/api/patient/fhir/profile') {
            data = { resourceType: 'Patient', name: [{ text: 'Synthetic Patient' }] }
          } else if (path === '/api/patient/fhir/appointments') {
            if (fhirUnavailable) status = 503
            data = { resourceType: 'Bundle', type: 'collection' }
          } else if (path === notificationPath) {
            const page = Number(url.searchParams.get('page'))
            const size = Number(url.searchParams.get('size'))
            if (notificationFixture === 'unavailable') status = 503
            const items = notificationFixture === 'empty' ? [] : notifications
            data = { items: items.slice(page * size, (page + 1) * size), totalItems: items.length, page, size }
          } else if (['/api/patient/insurance', '/api/patient/doctors', '/api/patient/facilities', `${patientBase}/history`].includes(path)) {
            data = []
          } else if (path === `${patientBase}/upcoming`) {
            data = [swapped ? refreshed : confirmed]
          } else if (path === patientBase) {
            data = method === 'POST' ? draft : [offered]
          } else if (path === `${patientBase}/draft`) {
            if (method === 'PUT') draftSaved = { ...draftSaved, ...body }
            data = draftSaved
          } else if (path === `${patientBase}/draft/submit`) {
            draftSaved = { ...draftSaved, status: 'INVALID', validationErrors: [{ field: 'reasonForVisit', message: 'Enter a visit reason.' }] }
            data = draftSaved
          } else if (path === `${patientBase}/draft/reopen`) {
            draftSaved = { ...draftSaved, status: 'DRAFT', validationErrors: [] }
            data = draftSaved
          } else if (path === `${patientBase}/original`) {
            data = swapped ? { ...confirmed, status: 'RESCHEDULED', lifecycle: { replacementAppointmentId: 'replacement' } } : confirmed
          } else if (path === `${patientBase}/replacement`) {
            data = swapped ? refreshed : offered
          } else if (path === `${patientBase}/expired`) {
            data = expired
          } else if (path === `${patientBase}/safety`) {
            data = { ...offered, appointmentId: 'safety', status: 'REFERRED_TO_CLINICAL_STAFF', proposal: undefined,
              emergencyGuidance: { message: 'Seek emergency assistance now.' } }
          } else if (path === `${patientBase}/safety/emergency-guidance/presented`) {
            data = {}
          } else if (path === `${patientBase}/original/reschedule`) {
            swapped = true
            data = refreshed
          } else if (path === `${staffBase}/dashboard`) {
            data = { total: 31, countsByStatus: { CONFIRMED: 28, TRIAGE_PENDING: 3 } }
          } else if (path === staffBase) {
            data = { page: Number(url.searchParams.get('page') ?? 0), size: 25, totalItems: 31, items: [staffRecord] }
          } else if (path === `${staffBase}/original/triage`) {
            data = [{ assessmentId: 'synthetic', status: 'COMPLETED', urgencyScore: 45, urgencyBand: 'SOON', auditHistory: [] }]
          } else if (path === `${staffBase}/original`) {
            data = { appointment: { ...staffRecord, status: attended ? 'COMPLETED' : 'CONFIRMED' }, validationErrors: [] }
          } else if (path === `${staffBase}/original/complete`) {
            attended = true
            data = { ...confirmed, status: 'COMPLETED' }
          } else if (path === '/api/staff/insurance') {
            data = { items: [], page: 0, size: 25, totalItems: 0 }
          } else if (path === '/api/admin/reminder-settings') {
            if (method === 'PUT') reminderDays = body.daysBefore
            data = { daysBefore: reminderDays }
          } else {
            status = 404
          }
          const contentType = status === 200 && path.startsWith('/api/patient/fhir/')
            ? 'application/fhir+json' : 'application/json'
          response.writeHead(status, { 'Content-Type': contentType })
          response.end(JSON.stringify(data ?? {}))
        })
      },
    }],
  })
  let page
  try {
    page = await openBrowser()
    const origin = `http://127.0.0.1:${server.httpServer.address().port}`
    const go = (path) => page.send('Page.navigate', { url: origin + path })
    const wait = (expression) => until(() => page.evaluate(`Boolean(${expression})`), expression)
    const text = (value) => wait(`document.body.textContent.includes(${JSON.stringify(value)})`)
    const clickable = (label) => `[...document.querySelectorAll('a, button')].find(element =>
      element.textContent.trim() === ${JSON.stringify(label)} && element.getClientRects().length && !element.disabled)`
    const click = async (label) => {
      await wait(clickable(label))
      await page.evaluate(`${clickable(label)}.click()`)
    }
    const button = (label) => wait(`[...document.querySelectorAll('button')].some(element =>
      element.textContent.trim() === ${JSON.stringify(label)} && !element.disabled)`)
    const viewport = (width) => page.send('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: false })
    const noOverflow = async () => assert.ok(await page.evaluate('document.documentElement.scrollWidth <= window.innerWidth'))
    const setSelect = (selector, value) => page.evaluate(`(() => {
      const field = document.querySelector(${JSON.stringify(selector)})
      field.value = ${JSON.stringify(value)}
      field.dispatchEvent(new Event('change', { bubbles: true }))
    })()`)
    const signIn = async (portal) => {
      await go(`/login/${portal}`)
      await wait('document.querySelector("#email")')
      await page.evaluate(`document.querySelector('#email').value = 'synthetic@example.test';
        document.querySelector('#password').value = 'fixture'; document.querySelector('[type=submit]').click()`)
    }
    const matches = (path, method = 'GET', start = 0) => calls.slice(start).filter((call) => call.path === path && call.method === method)
    const countSince = (start, prefix) => calls.slice(start).filter(({ path, method }) => path.startsWith(prefix) && method === 'GET').length

    await viewport(320)
    await signIn('patient')
    await text('Welcome, Synthetic Patient')
    await text('No submissions')
    const patientHomeReads = countSince(0, '/api/patient/')
    assert.equal(patientHomeReads, 5)
    if (!baselineRoot) {
      await noOverflow()
      assert.equal(await page.evaluate('window.scrollY'), 0)
      await wait('document.querySelectorAll(".notification-feed-compact li").length === 3')
      await page.evaluate('document.querySelector("[aria-labelledby=recent-notifications-title] a").click()')
      await text('Page 1 of 2')
      await noOverflow()
      assert.deepEqual(await page.evaluate('[...document.querySelectorAll(".notification-item h2")].slice(0, 3).map(item => item.textContent)'),
        ['Lab test reminder', 'Appointment rescheduled', 'Insurance verified'])
      assert.deepEqual(await page.evaluate('[...document.querySelectorAll(".notification-links a")].map(link => link.getAttribute("href"))'),
        ['/patient/appointments/replacement', '/patient/appointments/original'])
      assert.equal(await page.evaluate('document.querySelector(".notification-success a").getAttribute("href")'), '/patient/insurance/insurance-1')
      await text('New appointment time')
      await click('Next')
      await text('Page 2 of 2')
      assert.equal(await page.evaluate('document.querySelectorAll(".notification-item").length'), 1)
      notificationFixture = 'unavailable'
      await click('Refresh')
      await text('Could not reach the portal. Please try again.')
      assert.equal(matches(notificationPath).at(-1).query.get('page'), '0')
      notificationFixture = 'empty'
      await click('Try again')
      await text('You have no notifications.')
      assert.equal(await page.evaluate('document.querySelector("nav[aria-label^=Notification]") === null'), true)
      await click('Menu')
      await click('Patient home')
      await text('Welcome, Synthetic Patient')

      await click('Menu')
      await wait('document.querySelector("#portal-navigation [aria-current]")?.textContent === "Patient home"')
      await page.evaluate('document.querySelector("#portal-navigation a").focus()')
      await page.send('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Escape', code: 'Escape' })
      await wait('document.activeElement.textContent === "Menu" && document.activeElement.getAttribute("aria-expanded") === "false"')

      const activePortalLinks = () => page.evaluate(
        '[...document.querySelectorAll("#portal-navigation [aria-current]")].map(link => link.textContent)',
      )
      await click('Menu')
      await click('My appointments')
      await text('BOOK-001')
      assert.deepEqual(await activePortalLinks(), ['My appointments'])
      assert.equal(countSince(0, '/api/patient/fhir/'), 0)
      await click('History')
      await text('You have no appointments in your history.')
      assert.deepEqual(await activePortalLinks(), ['My appointments'])
      await page.evaluate(`(() => {
        const createObjectURL = URL.createObjectURL
        URL.createObjectURL = (blob) => {
          void blob.text().then(value => {
            window.downloadedFhir = { type: blob.type, data: JSON.parse(value) }
          })
          return createObjectURL(blob)
        }
        const clickAnchor = HTMLAnchorElement.prototype.click
        HTMLAnchorElement.prototype.click = function () {
          if (this.download) window.fhirFilename = this.download
          else clickAnchor.call(this)
        }
      })()`)
      fhirUnavailable = true
      await click('Download confirmed appointments (FHIR JSON)')
      await text('Could not reach the portal. Please try again.')
      assert.equal(await page.evaluate('Boolean(window.fhirFilename)'), false)
      fhirUnavailable = false
      await click('Download confirmed appointments (FHIR JSON)')
      await wait('window.downloadedFhir?.data.resourceType === "Bundle"')
      assert.equal(await page.evaluate('window.fhirFilename'), 'patient-appointments.fhir.json')
      assert.deepEqual(await page.evaluate('window.downloadedFhir'), {
        type: 'application/fhir+json', data: { resourceType: 'Bundle', type: 'collection' },
      })
      assert.equal(matches('/api/patient/fhir/appointments').at(-1).accept, 'application/fhir+json')
      await click('Menu')
      await click('Appointment requests')
      await text('New request')
      assert.deepEqual(await activePortalLinks(), ['Appointment requests'])
      await click('Menu')
      await click('Profile')
      await button('Download profile (FHIR JSON)')
      assert.equal(matches('/api/patient/fhir/profile').length, 0)
      await click('Download profile (FHIR JSON)')
      await wait('window.downloadedFhir?.data.resourceType === "Patient"')
      assert.equal(await page.evaluate('window.fhirFilename'), 'patient-profile.fhir.json')
      assert.deepEqual(await page.evaluate('window.downloadedFhir'), {
        type: 'application/fhir+json', data: { resourceType: 'Patient', name: [{ text: 'Synthetic Patient' }] },
      })
      assert.equal(matches('/api/patient/fhir/profile').at(-1).accept, 'application/fhir+json')
      await click('Menu')
      await click('Patient home')
      await text('Welcome, Synthetic Patient')

      await click('Request Appointment')
      await text('Save draft')
      assert.equal(matches(patientBase, 'POST').length, 1)
      await noOverflow()
      await setSelect('#visitType', 'CONSULTATION')
      await text('Do you consent to automated urgency assessment?')
      await setSelect('#preferredTime', 'custom')
      await text('Available from')
      await text('Available to')
      await click('Submit request')
      await text('Enter a visit reason.')
      await wait('document.activeElement.getAttribute("aria-labelledby") === "validation-title"')
      await wait('document.querySelector("[aria-current=step]")?.textContent === "Request"')
      assert.equal(matches(`${patientBase}/draft/submit`, 'POST').length, 1)
      assert.equal(matches(`${patientBase}/draft`, 'PUT')[0].body.triageConsent, null)
      await click('Reopen draft')
      await wait('document.querySelector("#reasonForVisit")?.getAttribute("aria-describedby") === "reasonForVisit-correction"')
      assert.equal(await page.evaluate('document.querySelector("#reasonForVisit-correction").textContent'), 'Enter a visit reason.')

      await go('/patient/appointments/expired')
      await button('Request a fresh proposal')
      assert.equal(await page.evaluate('document.body.textContent.includes("Accept proposal")'), false)
      await go('/patient/appointments/safety')
      await wait('document.querySelector("[role=alert]")?.textContent === "Seek emergency assistance now."')
      await until(() => matches(`${patientBase}/safety/emergency-guidance/presented`, 'POST').length === 1, 'safety guidance receipt')
      assert.equal(await page.evaluate('document.body.textContent.includes("Accept proposal")'), false)
    }

    await go('/patient/appointments/original')
    await button('Reschedule appointment')
    await click('Reschedule appointment')
    await wait('document.querySelector("#replacement-proposal option[value=replacement]")')
    await setSelect('#replacement-proposal', 'replacement')
    await button('Confirm reschedule')
    const beforeSwap = calls.length
    await click('Confirm reschedule')
    await text('Replacement appointment confirmed.')
    assert.deepEqual(matches(`${patientBase}/original/reschedule`, 'POST', beforeSwap).map(({ body }) => body), [{
      expectedUpdatedAt: revision, replacementAppointmentId: 'replacement', replacementExpectedUpdatedAt: replacementRevision,
    }])
    const originalReads = matches(`${patientBase}/original`, 'GET', beforeSwap).length
    assert.equal(originalReads, baselineRoot ? 1 : 0)
    assert.equal(await page.evaluate('document.body.textContent.includes("Urgency score")'), false)
    await click('Sign out')
    await text('Patient sign-in')

    roles = ['OFFICE_STAFF']
    const beforeStaffHome = calls.length
    await viewport(1280)
    await signIn('staff')
    await text('REQ-001')
    await text('All submitted')
    const staffHomeReads = countSince(beforeStaffHome, staffBase)
    assert.equal(staffHomeReads, 2)
    if (!baselineRoot) {
      await wait('document.querySelector("table th")?.textContent === "Request"')
      await noOverflow()
      await viewport(768)
      await noOverflow()
      await viewport(320)
      await noOverflow()
      await wait('getComputedStyle(document.querySelector(".portal-cell-label")).display !== "none"')
    }
    await page.evaluate('document.querySelector("#staff-search").value = "REQ"')
    const beforeFilter = calls.length
    await click('Apply filters')
    await text('Appointment results')
    await text('REQ-001')
    assert.equal(countSince(beforeFilter, staffBase), 1)
    if (!baselineRoot) assert.equal(await page.evaluate('document.activeElement.id'), 'staff-results-title')
    const beforeSameFilter = calls.length
    await click('Apply filters')
    await click('Next')
    await text('Page 2')
    const equalFilterReads = matches(staffBase, 'GET', beforeSameFilter)
      .filter(({ query }) => (query.get('page') ?? '0') === '0').length
    assert.equal(equalFilterReads, 0)
    const fromList = await page.evaluate('location.search')
    assert.match(fromList, /page=1/)
    await click('REQ-001')
    await text('Urgency score 45')
    await button('Mark completed')
    const beforeAttendance = calls.length
    await click('Mark completed')
    await click('Confirm completion')
    await text('Attendance recorded.')
    await wait(`[...document.querySelectorAll('dd, .portal-status')].some(element => element.textContent === 'Completed')`)
    assert.deepEqual(matches(`${staffBase}/original/complete`, 'POST', beforeAttendance).map(({ body }) => body), [{ expectedUpdatedAt: revision }])
    const attendanceTriageReads = matches(`${staffBase}/original/triage`, 'GET', beforeAttendance).length
    assert.equal(attendanceTriageReads, baselineRoot ? 1 : 0)
    await click(baselineRoot ? 'Back to staff dashboard' : 'Back to appointment list')
    await text('REQ-001')
    assert.equal(await page.evaluate('location.search'), baselineRoot ? '' : fromList)
    await go('/patient')
    await text('Access denied')
    assert.equal(await page.evaluate('document.querySelector("#portal-navigation")?.textContent.includes("Appointment requests") ?? false'), false)

    if (!baselineRoot) {
      await go('/staff/insurance')
      await text('No pending insurance submissions on this page.')
      await go('/admin')
      await text('Access denied')
      await click('Sign out')
      roles = ['ADMIN']
      await signIn('staff')
      await text('7 calendar days before the booking')
      const enterDays = (days) => page.evaluate(`(() => {
        const field = document.querySelector('#reminder-days')
        Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(field, ${JSON.stringify(days)})
        field.dispatchEvent(new Event('input', { bubbles: true }))
      })()`)
      await enterDays('91')
      await click('Save reminder settings')
      await text('Enter a whole number from 1 to 90.')
      assert.equal(matches('/api/admin/reminder-settings', 'PUT').length, 0)
      await enterDays('12')
      await click('Save reminder settings')
      await text('12 calendar days before the booking')
      assert.deepEqual(matches('/api/admin/reminder-settings', 'PUT').map(({ body }) => body), [{ daysBefore: 12 }])
      await click('Open staff dashboard')
      await text('Staff dashboard')
      await go('/staff/insurance')
      await text('Access denied')
    }

    context.diagnostic(JSON.stringify({ patientHomeReads, staffHomeReads, equalFilterReads, originalReads, attendanceTriageReads }))
  } finally {
    await page?.close()
    await server.close()
  }
})

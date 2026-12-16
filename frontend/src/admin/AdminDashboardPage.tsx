import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { isAxiosError } from 'axios'
import { Link } from 'react-router-dom'
import { api } from '../auth/api'
import { PageHeading } from '../components/PortalUi'
import { PatientResourceStatus } from '../patient/PatientResourceStatus'
import { usePatientResource } from '../patient/usePatientResource'
import { usePatientWrite } from '../patient/usePatientWrite'
import { staffPaths } from '../staff/staffResources'

const reminderSettingsPath = '/admin/reminder-settings'
const minimumDays = 1
const maximumDays = 90

interface ReminderSettings {
  daysBefore: number | null
}

function ReminderSettingsCard() {
  const settings = usePatientResource<ReminderSettings>(reminderSettingsPath)
  const { pending, error, write } = usePatientWrite()
  const [draft, setDraft] = useState<string | null>(null)
  const [validationError, setValidationError] = useState('')
  const [saved, setSaved] = useState(false)
  const [needsReview, setNeedsReview] = useState(false)
  const field = useRef<HTMLInputElement>(null)

  const savedDays = settings.data?.daysBefore
  const input = draft ?? (savedDays == null ? '' : String(savedDays))

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!settings.data || pending) return

    const daysBefore = Number(input)
    if (!input.trim()) {
      setValidationError('Enter how many days in advance to send reminders.')
      field.current?.focus()
      return
    }
    if (!Number.isInteger(daysBefore) || daysBefore < minimumDays || daysBefore > maximumDays) {
      setValidationError('Enter a whole number from 1 to 90.')
      field.current?.focus()
      return
    }

    setValidationError('')
    setSaved(false)
    setNeedsReview(false)
    void write(() => api.put<ReminderSettings>(reminderSettingsPath, { daysBefore }), ({ data }) => {
      settings.showSaved(data)
      setDraft(null)
      setSaved(true)
    }, (failure) => {
      const status = isAxiosError(failure) ? failure.response?.status : undefined
      if (status === undefined || status === 409 || status >= 500) {
        setDraft(null)
        setNeedsReview(true)
        settings.retry()
      }
    })
  }

  return (
    <section className="portal-section h-100" aria-labelledby="reminder-settings-title">
      <div className="card-body p-4">
        <h2 id="reminder-settings-title" className="h5 mb-3">Reminder settings</h2>
        {saved && <p className="alert alert-success" role="status">Reminder settings saved.</p>}
        {error && !needsReview && <p className="alert alert-danger" role="alert">{error}</p>}
        {needsReview && (
          <p className="alert alert-warning" role="alert">The save could not be confirmed. Check the current configuration before saving again.</p>
        )}
        <PatientResourceStatus {...settings} />
        {settings.data && (
          <>
            <dl className="mb-4">
              <dt>Current configuration</dt>
              <dd className="mb-0">
                {savedDays == null ? 'Not configured' : `${savedDays} calendar ${savedDays === 1 ? 'day' : 'days'} before the booking`}
              </dd>
            </dl>
            <form noValidate onSubmit={submit} aria-busy={pending}>
              <label htmlFor="reminder-days" className="form-label">Days before the booking</label>
              <input id="reminder-days" ref={field} type="number" inputMode="numeric" className="form-control"
                min={minimumDays} max={maximumDays} step={1} required disabled={pending} value={input}
                aria-describedby={validationError ? 'reminder-days-help reminder-days-error' : 'reminder-days-help'}
                aria-invalid={validationError ? true : undefined} onChange={(event) => {
                  setDraft(event.target.value)
                  setValidationError('')
                  setSaved(false)
                }} />
              <p id="reminder-days-help" className="form-text">
                Enter a whole number from 1 to 90. The next scheduled run uses the saved setting for eligible bookings.
              </p>
              {validationError && <p className="text-danger" role="alert" id="reminder-days-error">{validationError}</p>}
              <button className="btn btn-primary" type="submit" disabled={pending}>
                {pending ? 'Saving…' : 'Save reminder settings'}
              </button>
            </form>
          </>
        )}
      </div>
    </section>
  )
}

export function AdminDashboardPage() {
  return (
    <div className="portal-surface">
      <PageHeading title="Administrator dashboard" />
      <div className="row g-4">
        <div className="col-lg-8">
          <ReminderSettingsCard />
        </div>
        <div className="col-lg-4">
          <section className="portal-section h-100" aria-labelledby="appointment-monitoring-title">
            <div className="card-body p-4">
              <h2 id="appointment-monitoring-title" className="h5 mb-3">Appointment monitoring</h2>
              <p>View recent appointments, search requests, and open appointment details.</p>
              <Link className="btn btn-outline-secondary" to={staffPaths.home}>Open staff dashboard</Link>
            </div>
          </section>
        </div>
      </div>
    </div>
  )
}

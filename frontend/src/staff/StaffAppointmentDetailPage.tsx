import { useState } from 'react'
import { Link, useLocation, useParams } from 'react-router-dom'
import { appointmentStatus, clinicDateTime } from '../appointments/appointmentDisplay'
import { AppointmentStatus } from '../appointments/AppointmentStatus'
import { EmptyState, PageHeading } from '../components/PortalUi'
import { BookingDetails, SlotDetails, ValidationSummary } from '../appointments/AppointmentRequestDetails'
import { appointmentError, appointmentHttpStatus, visitTypes } from '../appointments/appointmentRequests'
import { RecordField } from '../patient/PatientRecordFields'
import { PatientResourceStatus } from '../patient/PatientResourceStatus'
import { formatInstant } from '../patient/patientResources'
import { usePatientResource } from '../patient/usePatientResource'
import { usePatientWrite } from '../patient/usePatientWrite'
import { recordAttendance, retryTriage, staffPaths, staffRecordPath } from './staffResources'
import type { StaffAppointment, TriageAssessment } from './staffResources'

function readable(value: string) {
  const text = value.toLowerCase().replaceAll('_', ' ')
  return text.charAt(0).toUpperCase() + text.slice(1)
}

function AssessmentDetails({ item }: { item: TriageAssessment }) {
  return (
    <section className="portal-section mb-3">
      <h3 className="h6">{readable(item.status)}</h3>
      {item.urgencyScore != null && <p className="mb-1">Urgency score {item.urgencyScore}</p>}
      {item.urgencyBand && <p className="mb-2">Urgency band {readable(item.urgencyBand)}</p>}
      <ol className="list-group list-group-numbered list-group-flush">
        {item.auditHistory.map(({ event, occurredAt, reasonCode }, index) => (
          <li className="list-group-item px-0" key={`${event}-${index}`}>
            {readable(event)} · <time dateTime={occurredAt}>{formatInstant(occurredAt)}</time>
            {reasonCode && <span className="text-body-secondary"> · {readable(reasonCode)}</span>}
          </li>
        ))}
      </ol>
    </section>
  )
}

type AttendanceAction = 'complete' | 'no-show'
const attendanceLabels = { complete: 'Mark completed', 'no-show': 'Mark no-show' }

export function StaffAppointmentDetailPage() {
  const { id = '' } = useParams()
  const path = staffRecordPath(staffPaths.appointments, id)
  return <AppointmentDetail key={path} path={path} />
}

function AppointmentDetail({ path }: { path: string }) {
  const { state } = useLocation()
  const staffSearch = typeof state?.staffSearch === 'string' && state.staffSearch.startsWith('?') ? state.staffSearch : ''
  const detail = usePatientResource<StaffAppointment>(path)
  const triage = usePatientResource<TriageAssessment[]>(`${path}/triage`)
  const { pending, write } = usePatientWrite()
  const [choice, setChoice] = useState<AttendanceAction | null>(null)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const saved = detail.data
  const appointment = saved?.appointment
  const canRetry = appointment?.status === 'TRIAGE_PENDING'
    && triage.data?.length === 1 && triage.data[0].status === 'PENDING_REVIEW'
  const busy = pending || detail.loading || triage.loading || !!detail.error || !!triage.error

  function refresh() {
    detail.retry()
    triage.retry()
  }

  function failed(failure: unknown) {
    const status = appointmentHttpStatus(failure)
    setError(appointmentError(failure))
    if (status === 409 || status === undefined || status >= 500) refresh()
  }

  function runRetry() {
    if (!appointment || busy || !canRetry) return
    setError('')
    setNotice('')
    void write(() => retryTriage(path, appointment.updatedAt), (result) => {
      detail.showSaved(result.appointment)
      triage.showSaved(result.assessments)
      setNotice(result.appointment.appointment.status === 'TRIAGE_PENDING'
        ? 'Triage is still pending.' : 'Triage retry saved.')
    }, failed)
  }

  function markAttendance(action: AttendanceAction) {
    if (!appointment || busy || appointment.status !== 'CONFIRMED' || !appointment.booking) return
    setChoice(null)
    setError('')
    setNotice('')
    void write(() => recordAttendance(path, action, appointment.updatedAt), (result) => {
      setNotice(`Attendance recorded. ${appointmentStatus(result.status)}.`)
      detail.retry()
    }, failed)
  }

  return (
    <article className="portal-surface">
      <Link className="d-inline-block mb-3" to={{ pathname: staffPaths.home, search: staffSearch }}>Back to appointment list</Link>
      <PageHeading title="Appointment details" actions={appointment && <AppointmentStatus status={appointment.status} />} />
      {error && <p className="alert alert-danger" role="alert">{error}</p>}
      {notice && <p className="alert alert-success" role="status">{notice}</p>}
      {pending && <p role="status">Saving…</p>}
      <PatientResourceStatus {...detail} />
      {appointment && saved && (
        <>
          <dl className="row g-3 mb-4 portal-section portal-section-accent">
            <div className="col-md-4 text-break"><RecordField label="Patient name">{appointment.patientName ?? 'Name unavailable'}</RecordField></div>
            <div className="col-md-4 text-break"><RecordField label="Patient ID">{appointment.patientId}</RecordField></div>
            <div className="col-md-4"><RecordField label="Visit type">{appointment.visitType ? visitTypes[appointment.visitType] : 'Appointment'}</RecordField></div>
            <div className="col-md-4"><RecordField label="Request reference">{appointment.requestReference ?? 'Not assigned'}</RecordField></div>
            <div className="col-md-4"><RecordField label="Appointment ID">{appointment.appointmentId}</RecordField></div>
            <div className="col-md-4"><RecordField label="Submitted">{clinicDateTime(appointment.submittedAt)}</RecordField></div>
            <div className="col-md-4"><RecordField label="Last updated">{clinicDateTime(appointment.updatedAt)}</RecordField></div>
          </dl>
          <ValidationSummary errors={saved.validationErrors} />
          {saved.safetyReferral && (
            <section className="alert alert-warning" aria-labelledby="safety-referral-title">
              <h2 id="safety-referral-title" className="h5">Emergency safety referral</h2>
              <p>{readable(saved.safetyReferral.reasonCode)} · {readable(saved.safetyReferral.decision)}</p>
              <dl className="mb-0">
                <dt>Criterion</dt>
                <dd>{readable(saved.safetyReferral.criterionId)} ({saved.safetyReferral.criterionVersion})</dd>
                <dt>Decision time</dt>
                <dd>{formatInstant(saved.safetyReferral.decidedAt)}</dd>
                <dt>Referred for review</dt>
                <dd>{formatInstant(saved.safetyReferral.referredAt)}</dd>
                <dt>Guidance presentation</dt>
                <dd className="mb-0">{saved.safetyReferral.guidancePresentedAt
                  ? formatInstant(saved.safetyReferral.guidancePresentedAt) : 'Awaiting portal receipt'}</dd>
              </dl>
            </section>
          )}
          {appointment.proposal && (
            <section className="portal-section mb-4">
              <h2 className="h5">Proposed appointment</h2>
              <SlotDetails slot={appointment.proposal} />
            </section>
          )}
          <BookingDetails request={{ booking: appointment.booking, lifecycle: saved.lifecycle }}
            detailPath={(id) => staffRecordPath(staffPaths.appointments, id)} />
          {appointment.status === 'CONFIRMED' && appointment.booking && (
            <section className="portal-section mb-4" aria-labelledby="attendance-title">
              <h2 id="attendance-title" className="h5">Attendance</h2>
              <p>Record completion at or after the booked start. Record a no-show at or after the booked end.</p>
              {!choice ? (
                <div className="d-flex flex-wrap gap-2">
                  <button className="btn btn-outline-primary" type="button" disabled={busy} onClick={() => setChoice('complete')}>Mark completed</button>
                  <button className="btn btn-outline-secondary" type="button" disabled={busy} onClick={() => setChoice('no-show')}>Mark no-show</button>
                </div>
              ) : (
                <div className="d-flex flex-wrap align-items-center gap-2" aria-label={attendanceLabels[choice]}>
                  <button className="btn btn-primary" type="button" disabled={busy} onClick={() => markAttendance(choice)}>
                    {choice === 'complete' ? 'Confirm completion' : 'Confirm no-show'}
                  </button>
                  <button className="btn btn-outline-secondary" type="button" onClick={() => setChoice(null)}>Cancel</button>
                </div>
              )}
            </section>
          )}
          <section className="border-top pt-4" aria-labelledby="triage-title">
            <h2 id="triage-title" className="h5">Triage assessments</h2>
            <PatientResourceStatus {...triage} />
            {triage.data?.length === 0 && <EmptyState title="No triage assessments." />}
            {triage.data?.map((item) => <AssessmentDetails key={item.assessmentId} item={item} />)}
            {canRetry && <button type="button" className="btn btn-primary" disabled={busy} onClick={runRetry}>Retry triage</button>}
          </section>
        </>
      )}
    </article>
  )
}

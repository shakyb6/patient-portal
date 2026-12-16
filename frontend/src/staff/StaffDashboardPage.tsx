import { Link, useSearchParams } from 'react-router-dom'
import { appointmentSlotLabel, appointmentStatus, clinicDateTime } from '../appointments/appointmentDisplay'
import { visitTypes } from '../appointments/appointmentRequests'
import { PatientResourceStatus } from '../patient/PatientResourceStatus'
import { RecordRow } from '../patient/PatientRecordFields'
import { usePatientResource } from '../patient/usePatientResource'
import { staffPaths, staffPageSize, staffRecordPath } from './staffResources'
import type { StaffAppointmentSummary, StaffCounts, StaffPage } from './staffResources'
import { StaffPagination } from './StaffPagination'

const statuses = [
  'SUBMITTED', 'VALIDATED', 'INVALID', 'UNDER_TRIAGE', 'TRIAGE_PENDING', 'REFERRED_TO_CLINICAL_STAFF',
  'AWAITING_PROPOSAL', 'AWAITING_PATIENT_RESPONSE', 'PROPOSAL_ACCEPTED', 'PROPOSAL_REJECTED',
  'CONFIRMED', 'CANCELLED', 'RESCHEDULED', 'COMPLETED', 'NO_SHOW',
]

function searchPath(filters: URLSearchParams) {
  const query = new URLSearchParams({ size: String(staffPageSize) })
  for (const key of ['q', 'status', 'visitType', 'page']) {
    const value = filters.get(key)
    if (value) query.set(key, value)
  }
  return `${staffPaths.appointments}?${query}`
}

function statusLink(status?: string) {
  return status ? `?status=${encodeURIComponent(status)}` : staffPaths.home
}

function Counts({ counts, selected }: { counts: StaffCounts; selected?: string }) {
  const cards = [{ status: '', label: 'All submitted', count: counts.total }, ...statuses
    .filter((status) => counts.countsByStatus[status] !== undefined)
    .map((status) => ({ status, label: appointmentStatus(status), count: counts.countsByStatus[status] }))]
  return (
    <div className="row row-cols-2 row-cols-md-3 row-cols-xl-4 g-3" aria-label="Appointment counts">
      {cards.map(({ status, label, count }) => (
        <div className="col" key={status}>
          <Link className={`card card-body h-100 rounded-4 bg-white shadow-sm text-decoration-none text-body ${selected === status ? 'border-success' : ''}`}
            to={statusLink(status)} aria-current={selected === status ? 'true' : undefined}>
            <span className="fw-semibold">{label}</span>
            <span className="h3 mb-0 mt-1">{count}</span>
          </Link>
        </div>
      ))}
    </div>
  )
}

export function StaffDashboardPage() {
  const [filters, setFilters] = useSearchParams()
  const counts = usePatientResource<StaffCounts>(`${staffPaths.appointments}/dashboard`)
  const results = usePatientResource<StaffPage<StaffAppointmentSummary>>(searchPath(filters))
  const hasFilters = ['q', 'status', 'visitType'].some((key) => Boolean(filters.get(key)))
  const selectedStatus = filters.get('q') || filters.get('visitType') ? undefined : filters.get('status') ?? ''

  function applyFilters(form: HTMLFormElement) {
    const data = new FormData(form)
    const next = new URLSearchParams()
    for (const key of ['q', 'status', 'visitType']) {
      const value = String(data.get(key) ?? '').trim()
      if (value) next.set(key, value)
    }
    setFilters(next)
  }

  return (
    <div className="d-grid gap-4">
      <section className="portal-surface">
        <h1>Staff dashboard</h1>
        <PatientResourceStatus {...counts} />
        {counts.data && <Counts counts={counts.data} selected={selectedStatus} />}
      </section>

      <section className="portal-surface" aria-labelledby="staff-results-title">
        <h2 id="staff-results-title" className="h4 mb-3">{hasFilters ? 'Appointment results' : 'Recent appointments'}</h2>
        <form className="row g-3 align-items-end mb-4" key={filters.toString()} onSubmit={(event) => {
          event.preventDefault()
          applyFilters(event.currentTarget)
        }}>
          <div className="col-md-5">
            <label className="form-label" htmlFor="staff-search">Appointment ID, request reference, or booking number</label>
            <input id="staff-search" className="form-control" name="q" defaultValue={filters.get('q') ?? ''} />
          </div>
          <div className="col-sm-6 col-md-3">
            <label className="form-label" htmlFor="staff-status">Status</label>
            <select className="form-select" id="staff-status" name="status" defaultValue={filters.get('status') ?? ''}>
              <option value="">All statuses</option>
              {statuses.map((status) => <option key={status} value={status}>{appointmentStatus(status)}</option>)}
            </select>
          </div>
          <div className="col-sm-6 col-md-3">
            <label className="form-label" htmlFor="staff-visit-type">Visit type</label>
            <select className="form-select" id="staff-visit-type" name="visitType" defaultValue={filters.get('visitType') ?? ''}>
              <option value="">All visit types</option>
              {Object.entries(visitTypes).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
            </select>
          </div>
          <div className="col-12 d-flex flex-wrap gap-3 align-items-center">
            <button className="btn btn-primary" type="submit">Apply filters</button>
            {hasFilters && <Link to={staffPaths.home}>Clear filters</Link>}
          </div>
        </form>

        <PatientResourceStatus {...results} />
        {results.data && (
          <>
            {results.data.items.length === 0 && <p className="text-body-secondary">No submitted appointments found.</p>}
            {results.data.items.length > 0 && (
              <ul className="list-group list-group-flush">
                {results.data.items.map((item) => {
                  const slot = item.booking?.slot ?? item.proposal
                  const assignedNames = slot && [slot.facilityName, slot.doctorName, slot.nurseName, slot.roomName].filter(Boolean)
                  return (
                    <RecordRow key={item.appointmentId} to={staffRecordPath(staffPaths.appointments, item.appointmentId)}
                      title={item.requestReference ?? item.appointmentId}>
                      <div className="small text-break">Patient name: {item.patientName ?? 'Name unavailable'}</div>
                      <div className="small text-break">Patient ID: {item.patientId}</div>
                      <div className="d-flex flex-wrap align-items-baseline gap-2">
                        <span className="badge text-bg-light border">{appointmentStatus(item.status)}</span>
                        <span>{item.visitType ? visitTypes[item.visitType] : 'Appointment'}</span>
                        {item.booking && <span className="text-break">{item.booking.appointmentNumber}</span>}
                      </div>
                      {slot && <div className="small mt-1">{appointmentSlotLabel(slot)} (clinic time)</div>}
                      {!!assignedNames?.length && <div className="small text-body-secondary text-break">{assignedNames.join(' · ')}</div>}
                      <div className="small text-body-secondary">Updated {clinicDateTime(item.updatedAt)}</div>
                    </RecordRow>
                  )
                })}
              </ul>
            )}
            <StaffPagination {...results.data} changePage={(page) => {
              const next = new URLSearchParams(filters)
              next.set('page', String(page))
              setFilters(next)
            }} />
          </>
        )}
      </section>
    </div>
  )
}

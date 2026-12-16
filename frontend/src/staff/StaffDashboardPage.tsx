import { useRef } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { appointmentSlotLabel, appointmentStatus, clinicDateTime } from '../appointments/appointmentDisplay'
import { visitTypes } from '../appointments/appointmentRequests'
import { AppointmentStatus } from '../appointments/AppointmentStatus'
import { EmptyState, PageHeading } from '../components/PortalUi'
import { PatientResourceStatus } from '../patient/PatientResourceStatus'
import { usePatientResource } from '../patient/usePatientResource'
import { staffPaths, staffPageSize, staffRecordPath } from './staffResources'
import type { StaffAppointmentSummary, StaffCounts, StaffPage } from './staffResources'
import { StaffPagination } from './StaffPagination'

const statuses = [
  'SUBMITTED', 'VALIDATED', 'INVALID', 'UNDER_TRIAGE', 'TRIAGE_PENDING', 'REFERRED_TO_CLINICAL_STAFF',
  'AWAITING_PROPOSAL', 'AWAITING_PATIENT_RESPONSE', 'PROPOSAL_ACCEPTED', 'PROPOSAL_REJECTED',
  'CONFIRMED', 'CANCELLED', 'RESCHEDULED', 'COMPLETED', 'NO_SHOW',
]
const priorityStatuses = ['TRIAGE_PENDING', 'REFERRED_TO_CLINICAL_STAFF', 'AWAITING_PATIENT_RESPONSE']
const columns = ['Request', 'Patient', 'Status', 'Appointment', 'Assigned resources'] as const

function searchPath(filters: URLSearchParams) {
  const query = new URLSearchParams({ size: String(staffPageSize) })
  for (const key of ['q', 'status', 'visitType', 'page']) {
    const value = filters.get(key)
    if (value && (key !== 'page' || value !== '0')) query.set(key, value)
  }
  return `${staffPaths.appointments}?${query}`
}

function statusLink(status?: string) {
  return status ? `?status=${encodeURIComponent(status)}` : staffPaths.home
}

function Counts({ counts, selected }: { counts: StaffCounts; selected?: string }) {
  const cards = [{ status: '', label: 'All submitted', count: counts.total }, ...priorityStatuses
    .map((status) => ({ status, label: appointmentStatus(status), count: counts.countsByStatus[status] ?? 0 }))]
  return (
    <div className="row row-cols-2 row-cols-xl-4 g-3" aria-label="Appointment counts">
      {cards.map(({ status, label, count }) => (
        <div className="col" key={status}>
          <Link className={`portal-section staff-count h-100 d-block text-decoration-none ${selected === status ? 'staff-count-selected' : ''}`}
            to={statusLink(status)} aria-current={selected === status ? 'true' : undefined}>
            <span className="d-block small fw-semibold">{label}</span>
            <span className="d-block h3 mb-0 mt-1">{count}</span>
          </Link>
        </div>
      ))}
    </div>
  )
}

function AppointmentTable({ items, search }: { items: StaffAppointmentSummary[]; search: string }) {
  return (
    <table className="table portal-table align-middle mb-0" role="table">
      <caption className="visually-hidden">Submitted appointments</caption>
      <thead role="rowgroup"><tr role="row">
        {columns.map((label) => <th key={label} scope="col" role="columnheader">{label}</th>)}
      </tr></thead>
      <tbody role="rowgroup">
        {items.map((item) => {
          const slot = item.booking?.slot ?? item.proposal
          const assigned = slot && [slot.facilityName, slot.doctorName, slot.nurseName, slot.roomName].filter(Boolean)
          const values = {
            Request: <><Link className="fw-semibold" to={staffRecordPath(staffPaths.appointments, item.appointmentId)}
              state={{ staffSearch: search }}>{item.requestReference ?? item.appointmentId}</Link>
              {item.booking && <div className="small text-body-secondary">{item.booking.appointmentNumber}</div>}</>,
            Patient: <><span className="fw-semibold">{item.patientName ?? 'Name unavailable'}</span>
              <div className="small text-body-secondary">ID {item.patientId}</div></>,
            Status: <AppointmentStatus status={item.status} />,
            Appointment: <><span>{item.visitType ? visitTypes[item.visitType] : 'Appointment'}</span>
              {slot && <div className="small">{appointmentSlotLabel(slot)} (clinic time)</div>}
              <div className="small text-body-secondary">Updated {clinicDateTime(item.updatedAt)}</div></>,
            'Assigned resources': assigned?.length ? assigned.join(' · ') : <span className="text-body-secondary">Unassigned</span>,
          }
          return (
            <tr key={item.appointmentId} role="row">
              {columns.map((label) => <td key={label} role="cell">
                <span className="portal-cell-label" aria-hidden="true">{label}</span>
                <div>{values[label]}</div>
              </td>)}
            </tr>
          )
        })}
      </tbody>
    </table>
  )
}

export function StaffDashboardPage() {
  const [filters, setFilters] = useSearchParams()
  const resultsHeading = useRef<HTMLHeadingElement>(null)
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
    if (searchPath(next) !== searchPath(filters)) {
      resultsHeading.current?.focus()
      setFilters(next)
    }
  }
  const filterKey = ['q', 'status', 'visitType'].map((key) => filters.get(key))
  const search = filters.size ? `?${filters}` : ''

  return (
    <div className="d-grid gap-4">
      <section aria-label="Staff overview">
        <PageHeading title="Staff dashboard" description="Monitor appointment requests and follow up on items that need attention." />
        <PatientResourceStatus {...counts} loadingLabel="Loading appointment counts…" />
        {counts.data && <>
          <Counts counts={counts.data} selected={selectedStatus} />
          <details className="mt-3">
            <summary className="fw-semibold">All status counts</summary>
            <ul className="list-unstyled d-flex flex-wrap gap-2 mt-2 mb-0">
              {statuses.filter((status) => counts.data?.countsByStatus[status] !== undefined).map((status) => (
                <li key={status}><Link className="btn btn-outline-secondary btn-sm" to={statusLink(status)}
                  aria-current={selectedStatus === status ? 'true' : undefined}>
                  {appointmentStatus(status)} ({counts.data?.countsByStatus[status]})
                </Link></li>
              ))}
            </ul>
          </details>
        </>}
      </section>

      <section className="portal-surface" aria-labelledby="staff-results-title">
        <h2 id="staff-results-title" ref={resultsHeading} tabIndex={-1} className="h4 mb-3">
          {hasFilters ? 'Appointment results' : 'Recent appointments'}
        </h2>
        <form className="portal-filter-bar rounded-3 p-3 mb-4" key={JSON.stringify(filterKey)} onSubmit={(event) => {
          event.preventDefault()
          applyFilters(event.currentTarget)
        }}>
          <div className="row g-3">
            <div className="col-lg-5">
              <label className="form-label" htmlFor="staff-search">Search appointments</label>
              <input id="staff-search" className="form-control" name="q" defaultValue={filters.get('q') ?? ''}
                aria-describedby="staff-search-help" />
              <div className="form-text" id="staff-search-help">Appointment ID, request reference, or booking number</div>
            </div>
            <div className="col-sm-6 col-lg-4">
              <label className="form-label" htmlFor="staff-status">Status</label>
              <select className="form-select" id="staff-status" name="status" defaultValue={filters.get('status') ?? ''}>
                <option value="">All statuses</option>
                {statuses.map((status) => <option key={status} value={status}>{appointmentStatus(status)}</option>)}
              </select>
            </div>
            <div className="col-sm-6 col-lg-3">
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
          </div>
        </form>

        <PatientResourceStatus {...results} loadingLabel="Loading appointments…" />
        {results.data && (
          <>
            {results.data.items.length === 0 && (
              <EmptyState title={hasFilters ? 'No appointments match these filters.' : 'No submitted appointments.'} />
            )}
            {results.data.items.length > 0 && (
              <AppointmentTable items={results.data.items} search={search} />
            )}
            <StaffPagination {...results.data} changePage={(page) => {
              const next = new URLSearchParams(filters)
              next.set('page', String(page))
              resultsHeading.current?.focus()
              setFilters(next)
            }} />
          </>
        )}
      </section>
    </div>
  )
}

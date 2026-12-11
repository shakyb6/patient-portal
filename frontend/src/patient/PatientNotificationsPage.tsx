import { useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { clinicDateTime } from '../appointments/appointmentDisplay'
import { appointmentPath } from '../appointments/appointmentRequests'
import { PatientResourceStatus } from './PatientResourceStatus'
import { formatInstant, patientPaths, recordPath } from './patientResources'
import type { NotificationPage, PatientNotification } from './patientResources'
import { usePatientResource } from './usePatientResource'

export function NotificationLinks({ notification }: { notification: PatientNotification }) {
  const { type, sourceId, replacementAppointmentId } = notification
  if (!sourceId) return null
  if (type === 'INSURANCE_VERIFIED' || type === 'INSURANCE_REJECTED') {
    return <Link to={recordPath(patientPaths.insurance, sourceId)}>View insurance submission</Link>
  }

  if (type === 'APPOINTMENT_RESCHEDULED' && replacementAppointmentId) {
    return (
      <div className="d-flex flex-wrap gap-3">
        <Link to={appointmentPath(replacementAppointmentId)}>View replacement appointment</Link>
        <Link to={appointmentPath(sourceId)}>View original appointment</Link>
      </div>
    )
  }

  return <Link to={appointmentPath(sourceId)}>View appointment</Link>
}

export function PatientNotificationsPage() {
  const [page, setPage] = useState(0)
  const heading = useRef<HTMLHeadingElement>(null)
  const resource = usePatientResource<NotificationPage>(`${patientPaths.notifications}?page=${page}&size=25`)
  const result = resource.data
  const pageNumber = (result?.page ?? page) + 1
  const hasNext = result ? pageNumber * result.size < result.totalItems : false

  function refresh() {
    setPage(0)
    resource.retry()
  }

  function goToPage(nextPage: number) {
    setPage(nextPage)
    heading.current?.focus()
  }

  return (
    <section className="portal-surface">
      <div className="d-flex flex-wrap align-items-start justify-content-between gap-3 mb-3">
        <h1 className="mb-0" tabIndex={-1} ref={heading}>Notifications</h1>
        <button type="button" className="btn btn-outline-secondary" disabled={resource.loading} onClick={refresh}>Refresh</button>
      </div>
      <PatientResourceStatus {...resource} />
      {result?.items.length === 0 && (
        <p className="text-body-secondary mb-0">{page === 0 ? 'You have no notifications.' : 'There are no notifications on this page.'}</p>
      )}
      {!!result?.items.length && (
        <ul className="list-group list-group-flush">
          {result.items.map((item) => (
            <li className="list-group-item bg-transparent px-0 py-3" key={item.notificationId}>
              <h2 className="h6 mb-1">{item.title}</h2>
              <p className="text-body-secondary small mb-2"><time dateTime={item.createdAt}>{formatInstant(item.createdAt)}</time></p>
              {item.bookedStart && <p className="mb-2">{clinicDateTime(item.bookedStart)} (clinic time)</p>}
              <NotificationLinks notification={item} />
            </li>
          ))}
        </ul>
      )}
      <nav className="d-flex flex-wrap align-items-center gap-3 mt-3" aria-label="Notification pages">
        <button className="btn btn-outline-secondary" type="button" disabled={resource.loading || pageNumber <= 1}
          onClick={() => goToPage(pageNumber - 2)}>Previous</button>
        <span aria-live="polite">Page {pageNumber}</span>
        <button className="btn btn-outline-secondary" type="button" disabled={resource.loading || !hasNext}
          onClick={() => goToPage(pageNumber)}>Next</button>
      </nav>
    </section>
  )
}

import { useRef, useState } from 'react'
import { NotificationFeed } from './NotificationFeed'
import { PatientResourceStatus } from './PatientResourceStatus'
import { patientPaths } from './patientResources'
import type { NotificationPage } from './patientResources'
import { usePatientResource } from './usePatientResource'

export function PatientNotificationsPage() {
  const [page, setPage] = useState(0)
  const heading = useRef<HTMLHeadingElement>(null)
  const resource = usePatientResource<NotificationPage>(`${patientPaths.notifications}?page=${page}&size=25`)
  const result = resource.data
  const pageNumber = (result?.page ?? page) + 1
  const totalPages = result ? Math.ceil(result.totalItems / result.size) : 0
  const hasNext = pageNumber < totalPages

  function refresh() {
    setPage(0)
    resource.retry()
  }

  function goToPage(nextPage: number) {
    setPage(nextPage)
    heading.current?.focus()
  }

  return (
    <section aria-labelledby="notifications-title">
      <header className="portal-section notifications-header d-flex flex-wrap align-items-start justify-content-between gap-3 mb-3">
        <div>
          <h1 className="mb-1" id="notifications-title" tabIndex={-1} ref={heading}>Notifications</h1>
          <p className="text-body-secondary mb-0">Appointment reminders, booking changes, and insurance updates.</p>
        </div>
        <button type="button" className="btn btn-outline-secondary" disabled={resource.loading} onClick={refresh}>Refresh</button>
      </header>
      <PatientResourceStatus {...resource} loadingLabel="Loading notifications…" />
      {result && (
        <NotificationFeed items={result.items}
          emptyTitle={page === 0 ? 'You have no notifications.' : 'There are no notifications on this page.'} />
      )}
      {(page > 0 || totalPages > 1) && (
        <nav className="portal-section d-flex flex-wrap align-items-center justify-content-between gap-2 mt-3" aria-label="Notification pages">
          <button className="btn btn-outline-secondary btn-sm" type="button" disabled={resource.loading || pageNumber <= 1}
            onClick={() => goToPage(pageNumber - 2)}>Previous</button>
          <span className="small text-body-secondary" aria-live="polite">
            Page {pageNumber}{totalPages >= pageNumber && ` of ${totalPages}`}
          </span>
          <button className="btn btn-outline-secondary btn-sm" type="button" disabled={resource.loading || !hasNext}
            onClick={() => goToPage(pageNumber)}>Next</button>
        </nav>
      )}
    </section>
  )
}

import { useEffect, useState } from 'react'
import { Link, NavLink } from 'react-router-dom'
import { appointmentSlotLabel } from './appointmentDisplay'
import { AppointmentStatus } from './AppointmentStatus'
import { EmptyState, PageHeading, ResourceStatus } from '../components/PortalUi'
import { FhirDownloadButton } from '../patient/FhirDownloadButton'
import { appointmentError, appointmentPath, appointmentRequests, bookingPaths, visitTypes } from './appointmentRequests'
import type { AppointmentRequest, BookingList } from './appointmentRequests'

export function AppointmentBookingsPage({ view }: { view: BookingList }) {
  const [bookings, setBookings] = useState<AppointmentRequest[] | null>(null)
  const [error, setError] = useState('')
  const [loadAttempt, setLoadAttempt] = useState(0)

  useEffect(() => {
    const active = new AbortController()
    appointmentRequests.bookings(view, active.signal).then((result) => {
      if (!active.signal.aborted) setBookings(result)
    }).catch((error: unknown) => {
      if (!active.signal.aborted) setError(appointmentError(error))
    })
    return () => active.abort()
  }, [view, loadAttempt])

  return (
    <section className="portal-surface">
      <PageHeading title="My appointments" actions={<FhirDownloadButton resource="appointments" />} />
      <nav className="nav nav-tabs mt-3 mb-4" aria-label="Booking views">
        <NavLink className="nav-link" to={bookingPaths.upcoming} end>Upcoming</NavLink>
        <NavLink className="nav-link" to={bookingPaths.history} end>History</NavLink>
      </nav>
      <h2 className="h5">{view === 'upcoming' ? 'Upcoming appointments' : 'Appointment history'}</h2>
      <ResourceStatus loading={!bookings && !error} error={error} loadingLabel="Loading appointments…" retry={() => {
        setError('')
        setLoadAttempt((attempt) => attempt + 1)
      }} />
      {bookings?.length === 0 && (
        <EmptyState title={view === 'upcoming' ? 'You have no upcoming appointments.' : 'You have no appointments in your history.'} />
      )}
      {bookings && bookings.length > 0 && (
        <ul className="list-group list-group-flush">
          {bookings.map(({ appointmentId, intake, booking, status }) => (
            <li key={appointmentId} className="list-group-item bg-transparent px-0 py-3">
              <div className="d-flex flex-wrap align-items-start justify-content-between gap-2">
                <div>
                  <Link className="fw-semibold" to={appointmentPath(appointmentId)} state={{ bookingView: view }}>
                    {intake?.visitType ? visitTypes[intake.visitType] : 'Appointment'}
                  </Link>
                  {booking && (
                    <>
                      <div>{appointmentSlotLabel(booking.slot)} (clinic time)</div>
                      <div className="small text-body-secondary text-break">Booking number {booking.appointmentNumber}</div>
                    </>
                  )}
                </div>
                <AppointmentStatus status={status} />
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

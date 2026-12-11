import { useEffect, useState } from 'react'
import { Link, NavLink } from 'react-router-dom'
import { appointmentSlotLabel, appointmentStatus } from './appointmentDisplay'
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
      <h1>My appointments</h1>
      <nav className="nav nav-tabs mt-3 mb-4" aria-label="Booking views">
        <NavLink className="nav-link" to={bookingPaths.upcoming} end>Upcoming</NavLink>
        <NavLink className="nav-link" to={bookingPaths.history} end>History</NavLink>
      </nav>
      <h2 className="h5">{view === 'upcoming' ? 'Upcoming appointments' : 'Appointment history'}</h2>
      {error && (
        <div className="alert alert-danger">
          <p role="alert">{error}</p>
          <button type="button" className="btn btn-outline-secondary" onClick={() => {
            setError('')
            setLoadAttempt((attempt) => attempt + 1)
          }}>Retry loading appointments</button>
        </div>
      )}
      {!bookings && !error && <p role="status">Loading appointments…</p>}
      {bookings?.length === 0 && (
        <p className="text-body-secondary mb-0">
          {view === 'upcoming' ? 'You have no upcoming appointments.' : 'You have no appointments in your history.'}
        </p>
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
                <span className="badge text-bg-light border">{appointmentStatus(status)}</span>
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

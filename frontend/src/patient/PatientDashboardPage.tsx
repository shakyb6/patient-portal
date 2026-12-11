import { Link } from 'react-router-dom'
import { appointmentSlotLabel } from '../appointments/appointmentDisplay'
import { appointmentPath, appointmentRequestsPath, bookingPaths, visitTypes } from '../appointments/appointmentRequests'
import type { AppointmentRequest, AppointmentSummary } from '../appointments/appointmentRequests'
import { NotificationLinks } from './PatientNotificationsPage'
import { PatientResourceStatus } from './PatientResourceStatus'
import { formatInstant, insuranceLabels, patientPaths, recordPath } from './patientResources'
import type { InsuranceSummary, NotificationPage, PatientProfile } from './patientResources'
import { usePatientResource } from './usePatientResource'
import './patientDashboard.css'

const pendingActions = [
  { status: 'AWAITING_PATIENT_RESPONSE', label: 'Review proposal' },
  { status: 'INVALID', label: 'Correct request' },
  { status: 'DRAFT', label: 'Continue draft' },
]

const quickLinks = [
  { label: 'Profile', to: patientPaths.profile },
  { label: 'Appointment history', to: bookingPaths.history },
  { label: 'Bills', to: patientPaths.bills },
  { label: 'Lab reports', to: patientPaths.labReports },
]

function SummaryCard({ title, value, to, detail, retry }: {
  title: string
  value: string | number
  to: string
  detail?: string
  retry?: () => void
}) {
  return (
    <div className="col">
      <div className="card dashboard-summary h-100 rounded-4 shadow-sm">
        <Link className="card-body p-3 p-xl-4 text-decoration-none" to={to}>
          <div className="d-flex align-items-start justify-content-between gap-2">
            <span className="fw-semibold text-body-secondary">{title}</span>
            <span className="dashboard-arrow" aria-hidden="true">→</span>
          </div>
          <div className={typeof value === 'number' ? 'h2 mb-0 mt-2' : 'h5 mb-0 mt-2'}>{value}</div>
          {detail && <p className="small text-body-secondary text-break mb-0 mt-1">{detail}</p>}
        </Link>
        {retry && (
          <div className="card-footer bg-transparent">
            <button type="button" className="btn btn-outline-secondary btn-sm" onClick={retry}>Retry insurance</button>
          </div>
        )}
      </div>
    </div>
  )
}

export function PatientDashboardPage() {
  const profile = usePatientResource<PatientProfile>(patientPaths.profile)
  const upcoming = usePatientResource<AppointmentRequest[]>(bookingPaths.upcoming)
  const requests = usePatientResource<AppointmentSummary[]>(appointmentRequestsPath)
  const insurance = usePatientResource<InsuranceSummary[]>(patientPaths.insurance)
  const notifications = usePatientResource<NotificationPage>(`${patientPaths.notifications}?page=0&size=3`)

  const name = profile.data?.fullName?.trim()
  const next = upcoming.data?.[0]
  const nextSlot = next?.booking?.slot
  const latestInsurance = insurance.data?.[0]
  const actions = pendingActions.flatMap(({ status, label }) =>
    (requests.data ?? [])
      .filter((request) => request.status === status && (status !== 'AWAITING_PATIENT_RESPONSE' || request.proposal))
      .map((request) => ({ request, label })),
  )

  return (
    <div className="patient-dashboard d-grid gap-4">
      <section className="dashboard-welcome rounded-4 p-4 p-md-5 shadow-sm" aria-labelledby="dashboard-welcome-title">
        <div className="d-flex flex-column flex-md-row align-items-md-center justify-content-between gap-3">
          <h1 className="mb-0 fw-semibold text-break" id="dashboard-welcome-title">{name ? `Welcome, ${name}` : 'Welcome'}</h1>
          <Link className="btn btn-light fw-semibold px-4 py-2 flex-shrink-0" to={appointmentRequestsPath}>Request Appointment</Link>
        </div>
        {profile.error && (
          <div className="d-flex flex-wrap align-items-center gap-2 mt-3">
            <span role="alert">Your name could not be loaded.</span>
            <button type="button" className="btn btn-sm btn-outline-light" onClick={profile.retry}>Retry profile</button>
          </div>
        )}
      </section>

      <section className="row row-cols-1 row-cols-sm-2 row-cols-xl-4 g-3" aria-label="Dashboard summary">
        <SummaryCard title="Upcoming appointments" to={bookingPaths.upcoming}
          value={upcoming.data?.length ?? (upcoming.loading ? 'Loading…' : 'Unavailable')} />
        <SummaryCard title="Requests needing action" to={appointmentRequestsPath}
          value={requests.data ? actions.length : requests.loading ? 'Loading…' : 'Unavailable'} />
        <SummaryCard title="Latest insurance submission"
          to={latestInsurance ? recordPath(patientPaths.insurance, latestInsurance.insuranceId) : patientPaths.insurance}
          value={latestInsurance ? insuranceLabels[latestInsurance.status]
            : insurance.data ? 'No submissions' : insurance.loading ? 'Loading…' : 'Unavailable'}
          detail={latestInsurance?.insurerName} retry={insurance.error ? insurance.retry : undefined} />
        <SummaryCard title="Total notifications" to={patientPaths.notifications}
          value={notifications.data?.totalItems ?? (notifications.loading ? 'Loading…' : 'Unavailable')} />
      </section>

      <div className="row g-4">
        <div className="col-lg-7">
          <section className="card dashboard-panel h-100 rounded-4 shadow-sm" aria-labelledby="next-appointment-title">
            <div className="card-body p-4">
              <h2 className="h5 mb-3" id="next-appointment-title">Next appointment</h2>
              <PatientResourceStatus {...upcoming} />
              {next && nextSlot && (
                <>
                  <p className="h4 mb-2">{next.intake?.visitType ? visitTypes[next.intake.visitType] : 'Appointment'}</p>
                  <p className="mb-1">{appointmentSlotLabel(nextSlot)} (clinic time)</p>
                  {(nextSlot.facilityName || nextSlot.facilityId) && (
                    <p className="text-body-secondary mb-2 text-break">Facility: {nextSlot.facilityName ?? nextSlot.facilityId}</p>
                  )}
                  <Link className="d-inline-block mt-2" to={appointmentPath(next.appointmentId)}>View appointment</Link>
                </>
              )}
              {upcoming.data?.length === 0 && (
                <>
                  <p className="text-body-secondary mb-2">You have no upcoming appointments.</p>
                  <Link to={appointmentRequestsPath}>Go to appointment requests</Link>
                </>
              )}
            </div>
          </section>
        </div>

        <div className="col-lg-5">
          <section className="card dashboard-panel h-100 rounded-4 shadow-sm" aria-labelledby="pending-actions-title">
            <div className="card-body p-4">
              <h2 className="h5 mb-3" id="pending-actions-title">Pending actions</h2>
              <PatientResourceStatus {...requests} />
              {requests.data && actions.length === 0 && <p className="text-body-secondary mb-0">No requests need your attention.</p>}
              {actions.length > 0 && (
                <ul className="list-group list-group-flush">
                  {actions.slice(0, 3).map(({ request, label }) => {
                    const title = request.visitType ? visitTypes[request.visitType] : 'Appointment request'
                    return (
                      <li className="list-group-item bg-transparent px-0 py-2" key={request.appointmentId}>
                        <div className="d-flex flex-wrap align-items-baseline justify-content-between gap-2">
                          <div>
                            <span className="fw-semibold">{title}</span>
                            {request.requestReference && (
                              <div className="small text-body-secondary text-break">{request.requestReference}</div>
                            )}
                          </div>
                          <Link to={appointmentPath(request.appointmentId)}
                            aria-label={[label, title, request.requestReference].filter(Boolean).join(' · ')}>{label}</Link>
                        </div>
                      </li>
                    )
                  })}
                </ul>
              )}
            </div>
          </section>
        </div>

        <div className="col-lg-7">
          <section className="card dashboard-panel h-100 rounded-4 shadow-sm" aria-labelledby="recent-notifications-title">
            <div className="card-body p-4">
              <div className="d-flex flex-wrap align-items-baseline justify-content-between gap-2 mb-2">
                <h2 className="h5 mb-0" id="recent-notifications-title">Recent notifications</h2>
                <Link to={patientPaths.notifications}>View all notifications</Link>
              </div>
              <PatientResourceStatus {...notifications} />
              {notifications.data?.items.length === 0 && <p className="text-body-secondary mb-0">You have no notifications.</p>}
              {!!notifications.data?.items.length && (
                <ul className="list-group list-group-flush">
                  {notifications.data.items.map((notification) => (
                    <li className="list-group-item bg-transparent px-0 py-2" key={notification.notificationId}>
                      <h3 className="h6 mb-1">{notification.title}</h3>
                      <time className="d-block text-body-secondary small mb-1" dateTime={notification.createdAt}>
                        {formatInstant(notification.createdAt)}
                      </time>
                      <NotificationLinks notification={notification} />
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </section>
        </div>

        <div className="col-lg-5">
          <nav className="card dashboard-panel h-100 rounded-4 shadow-sm" aria-labelledby="quick-links-title">
            <div className="card-body p-4">
              <h2 className="h5 mb-3" id="quick-links-title">Quick links</h2>
              <ul className="list-group list-group-flush">
                {quickLinks.map(({ label, to }) => (
                  <li className="list-group-item bg-transparent px-0 py-2" key={to}>
                    <Link className="d-flex justify-content-between gap-2 text-decoration-none" to={to}>
                      {label}<span className="dashboard-arrow" aria-hidden="true">→</span>
                    </Link>
                  </li>
                ))}
              </ul>
            </div>
          </nav>
        </div>
      </div>
    </div>
  )
}

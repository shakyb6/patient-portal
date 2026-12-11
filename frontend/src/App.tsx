import { useEffect, useRef } from 'react'
import { Link, Navigate, NavLink, Outlet, Route, Routes, matchPath, useLocation } from 'react-router-dom'
import { useAuth } from './auth/authContext'
import type { Role } from './auth/api'
import { SignIn } from './auth/SignIn'
import { loginPortals } from './auth/loginPortals'
import type { LoginPortal } from './auth/loginPortals'
import { AppointmentRequestPage } from './appointments/AppointmentRequestPage'
import { AppointmentRequestsPage } from './appointments/AppointmentRequestsPage'
import { AppointmentBookingsPage } from './appointments/AppointmentBookingsPage'
import { appointmentRequestsPath, bookingPaths } from './appointments/appointmentRequests'
import { PatientProfilePage } from './patient/PatientProfilePage'
import { PatientRecordsLayout } from './patient/PatientRecordsLayout'
import { PatientInsurancePage, PatientInsuranceDetailPage } from './patient/PatientInsurancePages'
import { PatientBillsPage, PatientBillDetailPage } from './patient/PatientBillPages'
import { PatientLabReportsPage, PatientLabReportDetailPage } from './patient/PatientLabReportPages'
import { PatientNotificationsPage } from './patient/PatientNotificationsPage'
import { PatientDashboardPage } from './patient/PatientDashboardPage'
import { patientPaths } from './patient/patientResources'

interface Portal {
  path: string
  label: string
  roles: Role[]
  loginPortal: LoginPortal
  description?: string
}

const patientPortal: Portal = {
  path: '/patient',
  label: 'Patient home',
  roles: ['PATIENT'],
  loginPortal: 'patient',
}

const appointmentDetailRoute = `${appointmentRequestsPath}/:id`
const recordSections = [patientPaths.insurance, patientPaths.bills, patientPaths.labReports]

function isPatientRecord(path: string) {
  return recordSections.some((section) => matchPath(section, path) || matchPath(`${section}/:id`, path))
}

const staffPortals: Portal[] = [
  {
    path: '/admin',
    label: 'Administration',
    roles: ['ADMIN'],
    loginPortal: 'staff',
    description: 'Clinic settings, including appointment reminders, will appear here when available.',
  },
  {
    path: '/staff',
    label: 'Office staff',
    roles: ['OFFICE_STAFF', 'ADMIN'],
    loginPortal: 'staff',
    description: 'Appointment monitoring tools will appear here when available.',
  },
]
const portals = [...staffPortals, patientPortal]

function requestedRoute(path: string) {
  const portal = portals.find((portal) => matchPath(portal.path, path))
  if (portal) return { portal, path: portal.path }
  if (matchPath(appointmentRequestsPath, path) || matchPath(appointmentDetailRoute, path)
    || matchPath(patientPaths.profile, path) || matchPath(patientPaths.notifications, path) || isPatientRecord(path)) {
    return { portal: patientPortal, path }
  }
  return null
}

function hasAccess(portal: Portal, roles: Role[]) {
  return portal.roles.some((role) => roles.includes(role))
}

function portalHome(roles: Role[], loginPortal?: LoginPortal) {
  return portals.find((portal) => (!loginPortal || portal.loginPortal === loginPortal)
    && hasAccess(portal, roles))?.path ?? '/access-denied'
}

function Brand() {
  return (
    <Link className="portal-brand" to="/">
      <span className="portal-mark" aria-hidden="true" />
      Patient Portal
    </Link>
  )
}

function LoginRoute({ portal }: { portal: LoginPortal }) {
  const { user, loginPortal } = useAuth()
  const { state } = useLocation()

  if (user) {
    const returnTo = state?.returnTo
    const requested = typeof returnTo === 'string' ? requestedRoute(returnTo) : null
    const destination = requested?.portal.loginPortal === portal && hasAccess(requested.portal, user.roles)
      ? requested.path
      : portalHome(user.roles, loginPortal ?? undefined)
    return <Navigate to={destination} replace />
  }

  return (
    <div className="public-shell">
      <header className="public-header container"><Brand /></header>
      <main className="sign-in-main container">
        <SignIn key={portal} portal={portal} />
      </main>
    </div>
  )
}

function HomeRoute() {
  const { user } = useAuth()
  return <Navigate to={user ? portalHome(user.roles) : '/login'} replace />
}

function RequireSignIn() {
  const { user, loginPortal } = useAuth()
  const { pathname } = useLocation()
  if (user) return <Outlet />
  const requested = requestedRoute(pathname)
  const destination = loginPortals[loginPortal ?? requested?.portal.loginPortal ?? 'patient'].path
  return <Navigate to={destination} replace state={loginPortal ? null : { returnTo: pathname }} />
}

function RequirePatient() {
  const { user } = useAuth()
  return user && hasAccess(patientPortal, user.roles) ? <Outlet /> : <AccessDenied />
}

function PortalLayout() {
  const { user, signOut, notice, dismissNotice } = useAuth()
  const { pathname } = useLocation()
  const main = useRef<HTMLElement>(null)

  useEffect(() => {
    main.current?.focus()
  }, [pathname])

  if (!user) return null

  const availablePortals = portals.filter((portal) => hasAccess(portal, user.roles))
  return (
    <>
      <a className="visually-hidden-focusable skip-link" href="#main-content">Skip to main content</a>
      <header className="portal-header">
        <div className="container d-flex align-items-center justify-content-between gap-3 py-3">
          <Brand />
          <button className="btn btn-outline-secondary btn-sm text-nowrap" onClick={signOut}>
            Sign out
          </button>
        </div>
        {availablePortals.length > 0 && (
          <nav className="container d-flex flex-wrap column-gap-4" aria-label="Portal sections">
            {availablePortals.map(({ path, label }) => (
              <NavLink className="portal-nav-link" key={path} to={path} end>{label}</NavLink>
            ))}
            {hasAccess(patientPortal, user.roles) && (
              <>
                <NavLink className={({ isActive }) => isActive || matchPath(bookingPaths.history, pathname)
                  ? 'portal-nav-link active' : 'portal-nav-link'} to={bookingPaths.upcoming} end>My appointments</NavLink>
                <NavLink className="portal-nav-link" to={appointmentRequestsPath} end>Appointment requests</NavLink>
                <NavLink className="portal-nav-link" to={patientPaths.profile} end>Profile</NavLink>
                <NavLink className={() => isPatientRecord(pathname) ? 'portal-nav-link active' : 'portal-nav-link'}
                  to={patientPaths.insurance} end>Records</NavLink>
                <NavLink className="portal-nav-link" to={patientPaths.notifications} end>Notifications</NavLink>
              </>
            )}
          </nav>
        )}
      </header>
      <main className="container portal-main" id="main-content" tabIndex={-1} ref={main}>
        {notice && (
          <div className="alert alert-warning d-flex align-items-start justify-content-between gap-3">
            <span role="alert">{notice}</span>
            <button className="btn-close flex-shrink-0" type="button" aria-label="Dismiss message" onClick={dismissNotice} />
          </div>
        )}
        <Outlet />
      </main>
    </>
  )
}

function PortalLanding({ portal }: { portal: Portal }) {
  const { user } = useAuth()

  if (!user || !hasAccess(portal, user.roles)) return <AccessDenied />

  return (
    <section className="portal-surface">
      <h1>{portal.label}</h1>
      <p className="text-body-secondary mb-0">{portal.description}</p>
    </section>
  )
}

function AccessDenied() {
  const { user } = useAuth()
  const home = user ? portalHome(user.roles) : '/login'
  return (
    <section className="portal-surface">
      <h1>Access denied</h1>
      <p className="text-body-secondary">Your account does not have permission to open this page.</p>
      {home !== '/access-denied' && <Link to={home}>Return to your portal</Link>}
    </section>
  )
}

function NotFound() {
  const { user } = useAuth()
  return (
    <div className="public-shell">
      <header className="public-header container"><Brand /></header>
      <main className="container portal-main">
        <section className="portal-surface">
          <h1>Page not found</h1>
          <p className="text-body-secondary">Check the address or return to the portal.</p>
          <Link to={user ? portalHome(user.roles) : '/login'}>{user ? 'Return to your portal' : 'Go to sign in'}</Link>
        </section>
      </main>
    </div>
  )
}

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<HomeRoute />} />
      <Route path="/login" element={<Navigate to={loginPortals.patient.path} replace />} />
      <Route path={loginPortals.patient.path} element={<LoginRoute portal="patient" />} />
      <Route path={loginPortals.staff.path} element={<LoginRoute portal="staff" />} />
      <Route element={<RequireSignIn />}>
        <Route element={<PortalLayout />}>
          {staffPortals.map((portal) => (
            <Route key={portal.path} path={portal.path} element={<PortalLanding portal={portal} />} />
          ))}
          <Route element={<RequirePatient />}>
            <Route path={patientPortal.path} element={<PatientDashboardPage />} />
            <Route path={appointmentRequestsPath} element={<AppointmentRequestsPage />} />
            <Route path={bookingPaths.upcoming} element={<AppointmentBookingsPage key="upcoming" view="upcoming" />} />
            <Route path={bookingPaths.history} element={<AppointmentBookingsPage key="history" view="history" />} />
            <Route path={appointmentDetailRoute} element={<AppointmentRequestPage />} />
            <Route path={patientPaths.profile} element={<PatientProfilePage />} />
            <Route path={patientPaths.notifications} element={<PatientNotificationsPage />} />
            <Route element={<PatientRecordsLayout />}>
              <Route path={patientPaths.insurance} element={<PatientInsurancePage />} />
              <Route path={`${patientPaths.insurance}/:id`} element={<PatientInsuranceDetailPage />} />
              <Route path={patientPaths.bills} element={<PatientBillsPage />} />
              <Route path={`${patientPaths.bills}/:id`} element={<PatientBillDetailPage />} />
              <Route path={patientPaths.labReports} element={<PatientLabReportsPage />} />
              <Route path={`${patientPaths.labReports}/:id`} element={<PatientLabReportDetailPage />} />
            </Route>
          </Route>
          <Route path="/access-denied" element={<AccessDenied />} />
        </Route>
      </Route>
      <Route path="*" element={<NotFound />} />
    </Routes>
  )
}

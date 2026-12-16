import { useEffect, useRef, useState } from 'react'
import { Link, Navigate, Outlet, Route, Routes, matchPath, useLocation } from 'react-router-dom'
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
import { StaffDashboardPage } from './staff/StaffDashboardPage'
import { StaffAppointmentDetailPage } from './staff/StaffAppointmentDetailPage'
import { StaffInsurancePage, StaffInsuranceDetailPage } from './staff/StaffInsurancePages'
import { staffPaths } from './staff/staffResources'
import { AdminDashboardPage } from './admin/AdminDashboardPage'

interface Portal {
  path: string
  label: string
  roles: Role[]
  loginPortal: LoginPortal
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

const adminPortal: Portal = {
  path: '/admin', label: 'Administration', roles: ['ADMIN'], loginPortal: 'staff',
}
const staffPortal: Portal = {
  path: staffPaths.home, label: 'Office staff', roles: ['OFFICE_STAFF', 'ADMIN'], loginPortal: 'staff',
}
const insurancePortal: Portal = {
  path: staffPaths.insurance, label: 'Insurance review', roles: ['OFFICE_STAFF'], loginPortal: 'staff',
}
const staffAppointmentRoute = `${staffPaths.appointments}/:id`
const staffInsuranceDetailRoute = `${staffPaths.insurance}/:id`
const portals = [adminPortal, staffPortal, patientPortal]

function requestedRoute(path: string) {
  const portal = portals.find((portal) => matchPath(portal.path, path))
  if (portal) return { portal, path: portal.path }
  if (matchPath(staffAppointmentRoute, path)) return { portal: staffPortal, path }
  if (matchPath(staffPaths.insurance, path) || matchPath(staffInsuranceDetailRoute, path)) {
    return { portal: insurancePortal, path }
  }
  if (matchPath(appointmentRequestsPath, path) || matchPath(appointmentDetailRoute, path)
    || matchPath(bookingPaths.upcoming, path) || matchPath(bookingPaths.history, path)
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
    const returnSearch = state?.returnSearch
    const requested = typeof returnTo === 'string' ? requestedRoute(returnTo) : null
    const destination = requested?.portal.loginPortal === portal && hasAccess(requested.portal, user.roles)
      ? { pathname: requested.path, search: typeof returnSearch === 'string' && returnSearch.startsWith('?') ? returnSearch : '' }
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
  const { pathname, search } = useLocation()
  if (user) return <Outlet />
  const requested = requestedRoute(pathname)
  const destination = loginPortals[loginPortal ?? requested?.portal.loginPortal ?? 'patient'].path
  return <Navigate to={destination} replace state={loginPortal ? null : { returnTo: pathname, returnSearch: search }} />
}

function RequirePortal({ portal }: { portal: Portal }) {
  const { user } = useAuth()
  return user && hasAccess(portal, user.roles) ? <Outlet /> : <AccessDenied />
}

function PortalLayout() {
  const { user, signOut, notice, dismissNotice } = useAuth()
  const { pathname, state } = useLocation()
  const main = useRef<HTMLElement>(null)
  const menuButton = useRef<HTMLButtonElement>(null)
  const [menuPath, setMenuPath] = useState<string | null>(null)
  const menuOpen = menuPath === pathname

  useEffect(() => {
    main.current?.focus({ preventScroll: true })
    window.scrollTo(0, 0)
  }, [pathname])

  if (!user) return null

  const availablePortals = portals.filter((portal) => hasAccess(portal, user.roles))
  const sections = availablePortals.map(({ path, label }) => ({
    path,
    label: path === staffPaths.home ? 'Staff dashboard' : label,
    active: pathname === path || (path === staffPaths.home && !!matchPath(staffAppointmentRoute, pathname)),
  }))
  if (hasAccess(insurancePortal, user.roles)) {
    sections.push({ path: insurancePortal.path, label: insurancePortal.label,
      active: pathname === insurancePortal.path || !!matchPath(staffInsuranceDetailRoute, pathname) })
  }
  if (hasAccess(patientPortal, user.roles)) {
    const bookingList = !!matchPath(bookingPaths.upcoming, pathname) || !!matchPath(bookingPaths.history, pathname)
    const appointmentDetail = !bookingList && !!matchPath(appointmentDetailRoute, pathname)
    sections.push(
      { path: bookingPaths.upcoming, label: 'My appointments', active: bookingList || (appointmentDetail && !!state?.bookingView) },
      { path: appointmentRequestsPath, label: 'Appointment requests', active: pathname === appointmentRequestsPath
        || (appointmentDetail && !state?.bookingView) },
      { path: patientPaths.profile, label: 'Profile', active: pathname === patientPaths.profile },
      { path: patientPaths.insurance, label: 'Records', active: isPatientRecord(pathname) },
      { path: patientPaths.notifications, label: 'Notifications', active: pathname === patientPaths.notifications },
    )
  }
  return (
    <div className="portal-shell">
      <a className="visually-hidden-focusable skip-link" href="#main-content">Skip to main content</a>
      <header className="portal-header">
        <div className="portal-topbar">
          <Brand />
          <div className="d-flex gap-2">
            <button ref={menuButton} className="btn btn-outline-secondary btn-sm portal-menu-toggle" type="button"
              aria-expanded={menuOpen} aria-controls="portal-navigation"
              onClick={() => setMenuPath(menuOpen ? null : pathname)}>Menu</button>
            <button className="btn btn-outline-secondary btn-sm text-nowrap" type="button" onClick={signOut}>Sign out</button>
          </div>
        </div>
      </header>
      <nav className={`portal-sidebar${menuOpen ? ' is-open' : ''}`} id="portal-navigation" aria-label="Portal sections"
        onKeyDown={(event) => {
          if (event.key === 'Escape' && menuOpen) {
            setMenuPath(null)
            menuButton.current?.focus()
          }
        }}>
        {sections.map(({ path, label, active }) => (
          <Link className="portal-nav-link" key={path} to={path} aria-current={active ? 'location' : undefined}
            onClick={() => {
              setMenuPath(null)
              if (pathname === path) main.current?.focus({ preventScroll: true })
            }}>{label}</Link>
        ))}
      </nav>
      <main className="portal-main" id="main-content" tabIndex={-1} ref={main}>
        {notice && (
          <div className="alert alert-warning d-flex align-items-start justify-content-between gap-3">
            <span role="alert">{notice}</span>
            <button className="btn-close flex-shrink-0" type="button" aria-label="Dismiss message" onClick={dismissNotice} />
          </div>
        )}
        <Outlet />
      </main>
    </div>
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
          <Route element={<RequirePortal portal={adminPortal} />}>
            <Route path={adminPortal.path} element={<AdminDashboardPage />} />
          </Route>
          <Route element={<RequirePortal portal={staffPortal} />}>
            <Route path={staffPortal.path} element={<StaffDashboardPage />} />
            <Route path={staffAppointmentRoute} element={<StaffAppointmentDetailPage />} />
          </Route>
          <Route element={<RequirePortal portal={insurancePortal} />}>
            <Route path={insurancePortal.path} element={<StaffInsurancePage />} />
            <Route path={staffInsuranceDetailRoute} element={<StaffInsuranceDetailPage />} />
          </Route>
          <Route element={<RequirePortal portal={patientPortal} />}>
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

import { useEffect, useRef } from 'react'
import { Link, Navigate, NavLink, Outlet, Route, Routes, matchPath, useLocation } from 'react-router-dom'
import { useAuth } from './auth/authContext'
import type { Role } from './auth/api'
import { SignIn } from './auth/SignIn'
import { loginPortals } from './auth/loginPortals'
import type { LoginPortal } from './auth/loginPortals'

interface Portal {
  path: string
  label: string
  roles: Role[]
  loginPortal: LoginPortal
  description: string
}

const portals: Portal[] = [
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
  {
    path: '/patient',
    label: 'Patient home',
    roles: ['PATIENT'],
    loginPortal: 'patient',
    description: 'Your appointments, records, and notifications will appear here when available.',
  },
]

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
    const requested = typeof returnTo === 'string'
      ? portals.find((section) => section.loginPortal === portal && matchPath(section.path, returnTo))
      : undefined
    const destination = requested && hasAccess(requested, user.roles)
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
  const requested = portals.find((portal) => matchPath(portal.path, pathname))
  const destination = loginPortals[loginPortal ?? requested?.loginPortal ?? 'patient'].path
  return <Navigate to={destination} replace state={loginPortal ? null : { returnTo: pathname }} />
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
          {portals.map((portal) => (
            <Route key={portal.path} path={portal.path} element={<PortalLanding portal={portal} />} />
          ))}
          <Route path="/access-denied" element={<AccessDenied />} />
        </Route>
      </Route>
      <Route path="*" element={<NotFound />} />
    </Routes>
  )
}

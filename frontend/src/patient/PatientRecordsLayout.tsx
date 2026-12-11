import { NavLink, Outlet } from 'react-router-dom'
import { patientPaths } from './patientResources'

export function PatientRecordsLayout() {
  return (
    <section className="portal-surface">
      <nav className="nav nav-tabs mb-4" aria-label="Patient records">
        <NavLink className="nav-link" to={patientPaths.insurance}>Insurance</NavLink>
        <NavLink className="nav-link" to={patientPaths.bills}>Bills</NavLink>
        <NavLink className="nav-link" to={patientPaths.labReports}>Lab reports</NavLink>
      </nav>
      <Outlet />
    </section>
  )
}

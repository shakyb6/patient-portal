import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'

export function RecordRow({ to, title, children }: { to: string; title: string; children: ReactNode }) {
  return (
    <li className="list-group-item bg-transparent px-0 py-3">
      <Link className="fw-semibold text-break" to={to}>{title}</Link>
      <div className="mt-1">{children}</div>
    </li>
  )
}

export function RecordField({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div>
      <dt>{label}</dt>
      <dd className="text-break">{children}</dd>
    </div>
  )
}

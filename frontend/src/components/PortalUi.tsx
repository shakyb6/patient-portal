import type { ReactNode } from 'react'

export function PageHeading({ title, description, actions }: {
  title: string
  description?: string
  actions?: ReactNode
}) {
  return (
    <div className="d-flex flex-wrap align-items-start justify-content-between gap-3 mb-4">
      <div className="text-break">
        <h1 className={description ? 'mb-1' : 'mb-0'}>{title}</h1>
        {description && <p className="text-body-secondary mb-0">{description}</p>}
      </div>
      {actions}
    </div>
  )
}

type StatusTone = 'neutral' | 'success' | 'attention' | 'danger'

export function StatusBadge({ children, tone = 'neutral' }: { children: ReactNode; tone?: StatusTone }) {
  return <span className={`portal-status portal-status-${tone}`}>{children}</span>
}

export function ResourceStatus({ loading, error, retry, loadingLabel = 'Loading…', retryDisabled }: {
  loading: boolean
  error?: string
  retry: () => void
  loadingLabel?: string
  retryDisabled?: boolean
}) {
  if (loading) return <p className="portal-state portal-state-neutral" role="status">{loadingLabel}</p>
  if (!error) return null
  return (
    <div className="alert alert-danger portal-state">
      <p role="alert">{error}</p>
      <button type="button" className="btn btn-outline-secondary btn-sm" onClick={retry} disabled={retryDisabled}>Try again</button>
    </div>
  )
}

export function EmptyState({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="portal-state portal-state-neutral">
      <p className={children ? 'fw-semibold mb-2' : 'fw-semibold mb-0'}>{title}</p>
      {children}
    </div>
  )
}

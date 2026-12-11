export function PatientResourceStatus({ loading, error, retry }: {
  loading: boolean
  error?: string
  retry: () => void
}) {
  if (loading) return <p role="status">Loading…</p>
  if (!error) return null

  return (
    <div className="alert alert-danger">
      <p role="alert">{error}</p>
      <button type="button" className="btn btn-outline-secondary" onClick={retry}>Retry</button>
    </div>
  )
}

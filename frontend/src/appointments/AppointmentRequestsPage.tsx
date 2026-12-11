import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { appointmentStatus } from './appointmentDisplay'
import { appointmentError, appointmentPath, appointmentRequests, visitTypes } from './appointmentRequests'
import type { AppointmentSummary } from './appointmentRequests'

export function AppointmentRequestsPage() {
  const [requests, setRequests] = useState<AppointmentSummary[] | null>(null)
  const [loadAttempt, setLoadAttempt] = useState(0)
  const [loadError, setLoadError] = useState('')
  const [createError, setCreateError] = useState('')
  const [creating, setCreating] = useState(false)
  const scope = useRef<AbortController | null>(null)
  const writing = useRef(false)
  const navigate = useNavigate()

  useEffect(() => {
    const active = new AbortController()
    scope.current = active
    appointmentRequests.list(active.signal).then((result) => {
      if (!active.signal.aborted) setRequests(result)
    }).catch((error: unknown) => {
      if (!active.signal.aborted) setLoadError(appointmentError(error))
    })
    return () => active.abort()
  }, [loadAttempt])

  async function createDraft() {
    const active = scope.current
    if (!active || active.signal.aborted || writing.current) return
    writing.current = true
    setCreating(true)
    setCreateError('')
    try {
      const draft = await appointmentRequests.create()
      if (!active.signal.aborted) void navigate(appointmentPath(draft.appointmentId))
    } catch (error) {
      if (!active.signal.aborted) setCreateError(appointmentError(error))
    } finally {
      writing.current = false
      if (!active.signal.aborted) setCreating(false)
    }
  }

  return (
    <section className="portal-surface">
      <div className="d-flex flex-wrap gap-3 justify-content-between align-items-start mb-3">
        <h1 className="mb-0">Appointment requests</h1>
        <button type="button" className="btn btn-primary" onClick={() => void createDraft()} disabled={creating}>
          {creating ? 'Creating draft…' : 'New request'}
        </button>
      </div>
      {createError && <p role="alert" className="alert alert-danger">{createError}</p>}
      {loadError && (
        <div className="alert alert-danger">
          <p role="alert">{loadError}</p>
          <button type="button" className="btn btn-outline-secondary" disabled={creating} onClick={() => {
            setLoadError('')
            setLoadAttempt((attempt) => attempt + 1)
          }}>Retry loading requests</button>
        </div>
      )}
      {!requests && !loadError && <p role="status">Loading appointment requests…</p>}
      {requests?.length === 0 && <p className="text-body-secondary mb-0">You have no appointment requests yet.</p>}
      {requests && requests.length > 0 && (
        <ul className="list-group list-group-flush">
          {requests.map((request) => {
            const title = request.visitType ? visitTypes[request.visitType] : 'Untitled request'
            return (
              <li key={request.appointmentId} className="list-group-item bg-transparent px-0 py-3">
                <div className="d-flex flex-wrap align-items-center justify-content-between gap-2">
                  <div>
                    <Link className="fw-semibold" to={appointmentPath(request.appointmentId)}>{title}</Link>
                    {request.requestReference && (
                      <span className="d-block text-body-secondary small text-break">{request.requestReference}</span>
                    )}
                  </div>
                  <span className="badge text-bg-light border">{appointmentStatus(request.status)}</span>
                </div>
              </li>
            )
          })}
        </ul>
      )}
    </section>
  )
}

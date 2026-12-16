import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { AppointmentDraftForm, EmergencyGuidance } from './AppointmentDraftForm'
import { BookingDetails, ProposalOptions, SavedRequest, ValidationSummary } from './AppointmentRequestDetails'
import { BookingActions } from './BookingActions'
import { DeleteDraftAction } from './DeleteDraftAction'
import { appointmentStatus } from './appointmentDisplay'
import { appointmentError, appointmentHttpStatus, appointmentPath, appointmentRequests, appointmentRequestsPath, bookingPaths } from './appointmentRequests'
import type { AppointmentRequest, DraftFields } from './appointmentRequests'

type BookingChange = { action: 'cancel' } | { action: 'reschedule'; replacementId: string }

async function refreshDetails(id: string, signal: AbortSignal, show: (request: AppointmentRequest) => void, replacementId?: string) {
  const original = appointmentRequests.read(id, signal).then((request) => {
    if (!signal.aborted) show(request)
  })
  const replacement = replacementId && appointmentRequests.read(replacementId, signal).catch((error: unknown) => {
    if (appointmentHttpStatus(error) !== 404) throw error
  })
  const results = await Promise.allSettled([original, replacement])
  const failure = results.find((result) => result.status === 'rejected')
  if (failure?.status === 'rejected') throw failure.reason
}

function SafetyReferralGuidance({ id, message }: { id: string; message: string }) {
  useEffect(() => {
    // Delivery is retried when the patient opens the detail again. The server keeps the first receipt.
    void appointmentRequests.recordEmergencyGuidancePresentation(id).catch(() => undefined)
  }, [id])
  return <EmergencyGuidance message={message} />
}

function AppointmentRequestScreen({ id }: { id: string }) {
  const [request, setRequest] = useState<AppointmentRequest | null>(null)
  const [loadAttempt, setLoadAttempt] = useState(0)
  const [loading, setLoading] = useState(true)
  const [pending, setPending] = useState(false)
  const [needsRefresh, setNeedsRefresh] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [reviewVersion, setReviewVersion] = useState(0)
  const scope = useRef<AbortController | null>(null)
  const writing = useRef(false)
  const recoveryReplacement = useRef<string | undefined>(undefined)
  const navigate = useNavigate()
  const { state } = useLocation()

  useEffect(() => {
    const active = new AbortController()
    scope.current = active
    async function load() {
      try {
        await refreshDetails(id, active.signal, setRequest, recoveryReplacement.current)
        if (active.signal.aborted) return
        recoveryReplacement.current = undefined
        setNeedsRefresh(false)
      } catch (error) {
        if (!active.signal.aborted) setError(appointmentError(error))
      } finally {
        if (!active.signal.aborted) setLoading(false)
      }
    }

    void load()
    return () => active.abort()
  }, [id, loadAttempt])

  function reload() {
    setError('')
    setNotice('')
    setLoading(true)
    setLoadAttempt((attempt) => attempt + 1)
  }

  async function write(
    mutate: (signal: AbortSignal) => Promise<AppointmentRequest>,
    successMessage = '',
    bookingChange?: BookingChange,
  ) {
    const active = scope.current
    if (!active || active.signal.aborted || writing.current || loading || needsRefresh) return
    writing.current = true
    setPending(true)
    setError('')
    setNotice('')

    try {
      const result = await mutate(active.signal)
      if (active.signal.aborted) return
      if (bookingChange?.action === 'reschedule') {
        // The returned replacement confirms the swap, even if refreshing the original fails.
        await refreshDetails(id, active.signal, setRequest).catch(() => undefined)
        if (!active.signal.aborted) {
          void navigate(appointmentPath(result.appointmentId), {
            state: { rescheduled: true, originalAppointmentId: result.originalAppointmentId },
          })
        }
        return
      }
      setRequest(result)
      setNotice(successMessage)
    } catch (error) {
      if (active.signal.aborted) return
      const message = appointmentError(error)
      const status = appointmentHttpStatus(error)
      const uncertainBooking = bookingChange && (status === undefined || status >= 500)
      if (status === 409 || uncertainBooking) {
        recoveryReplacement.current = bookingChange?.action === 'reschedule' ? bookingChange.replacementId : undefined
        try {
          await refreshDetails(id, active.signal, setRequest, recoveryReplacement.current)
          if (active.signal.aborted) return
          recoveryReplacement.current = undefined
          setError(`${message} The latest saved request is shown below.`)
        } catch {
          if (active.signal.aborted) return
          setNeedsRefresh(true)
          setError(`${message} The latest request could not be loaded. Reload it before trying again.`)
        }
        if (bookingChange) setReviewVersion((version) => version + 1)
      } else {
        setError(message)
      }
    } finally {
      writing.current = false
      if (!active.signal.aborted) setPending(false)
    }
  }

  function save(draft: DraftFields, submit: boolean) {
    void write(async (signal) => {
      const saved = await appointmentRequests.save(id, draft)
      if (!submit || signal.aborted) return saved
      setRequest(saved)
      return appointmentRequests.changeStatus(id, 'submit')
    }, submit ? '' : 'Draft saved.')
  }

  async function deleteDraft(draft: AppointmentRequest) {
    const active = scope.current
    if (!active || active.signal.aborted || writing.current || loading || needsRefresh) return
    writing.current = true
    setPending(true)
    setError('')
    setNotice('')

    function returnToList(result: 'deleted' | 'missing') {
      if (!active?.signal.aborted) {
        void navigate(appointmentRequestsPath, { replace: true, state: { draftDeletion: result } })
      }
    }

    try {
      await appointmentRequests.deleteDraft(draft, active.signal)
      returnToList('deleted')
    } catch (error) {
      if (active.signal.aborted) return
      const status = appointmentHttpStatus(error)
      if (status === 404) {
        returnToList('missing')
      } else if (status === 409 || status === undefined || status >= 500) {
        try {
          await refreshDetails(id, active.signal, setRequest)
          if (!active.signal.aborted) setError(`${appointmentError(error)} The latest saved request is shown below.`)
        } catch (refreshError) {
          if (active.signal.aborted) return
          if (appointmentHttpStatus(refreshError) === 404) returnToList('missing')
          else {
            setNeedsRefresh(true)
            setError(`${appointmentError(error)} Reload the request before trying again.`)
          }
        }
      } else {
        setError(appointmentError(error))
      }
    } finally {
      writing.current = false
      if (!active.signal.aborted) setPending(false)
    }
  }

  const busy = loading || pending || needsRefresh
  const originalId = request?.originalAppointmentId
    ?? (typeof state?.originalAppointmentId === 'string' ? state.originalAppointmentId : undefined)
  return (
    <article className="portal-surface">
      {request?.booking ? <Link to={state?.bookingView === 'history' ? bookingPaths.history : bookingPaths.upcoming}>Back to my appointments</Link>
        : <Link to={appointmentRequestsPath}>Back to appointment requests</Link>}
      <h1 className="mt-3">{request?.booking ? 'Appointment details' : 'Appointment request'}</h1>
      {request && (
        <div className="d-flex flex-wrap align-items-center gap-2 mb-4">
          <span className="badge text-bg-light border">{appointmentStatus(request.status)}</span>
          {request.requestReference && <span className="text-body-secondary text-break">Reference {request.requestReference}</span>}
        </div>
      )}
      {error && <p role="alert" className="alert alert-danger">{error}</p>}
      {notice && <p role="status" className="alert alert-success">{notice}</p>}
      {request?.status === 'CONFIRMED' && state?.rescheduled && (
        <p role="status" className="alert alert-success">Replacement appointment confirmed.</p>
      )}
      {(loading || pending) && <p role="status">{pending ? 'Updating request…' : 'Loading request…'}</p>}
      {(!request || needsRefresh) && error && !loading && (
        <button type="button" className="btn btn-outline-secondary mb-3" onClick={reload}>Reload request</button>
      )}
      {request && (
        <>
          {request.emergencyGuidance && <SafetyReferralGuidance id={id} message={request.emergencyGuidance.message} />}
          <ValidationSummary errors={request.validationErrors} />
          {request.status === 'DRAFT' ? (
            <>
              <AppointmentDraftForm key={request.updatedAt} request={request} busy={busy} onSave={save} />
              {request.canDeleteDraft && (
                <div className="border-top mt-4 pt-3">
                  <DeleteDraftAction key={request.updatedAt} busy={busy} warnAboutEdits
                    onDelete={() => deleteDraft(request)} />
                </div>
              )}
            </>
          ) : (
            <>
              {request.status === 'INVALID' && (
                <button type="button" className="btn btn-primary mb-4" disabled={busy}
                  onClick={() => void write(() => appointmentRequests.changeStatus(id, 'reopen'))}>
                  Reopen draft
                </button>
              )}
              <ProposalOptions request={request} busy={busy}
                respond={(action) => void write(() => appointmentRequests.respond(request, action))} />
              <BookingDetails request={request} originalId={originalId} />
              {request.status === 'CONFIRMED' && request.booking && (
                <BookingActions key={`${request.updatedAt}:${reviewVersion}`} request={request} busy={busy}
                  onCancel={(reason) => void write(() => appointmentRequests.cancel(request, reason), 'Appointment cancelled.', { action: 'cancel' })}
                  onReschedule={(replacement) => void write(() => appointmentRequests.reschedule(request, replacement), '', {
                    action: 'reschedule', replacementId: replacement.appointmentId,
                  })} />
              )}
              <SavedRequest request={request} />
            </>
          )}
        </>
      )}
    </article>
  )
}

export function AppointmentRequestPage() {
  const { id } = useParams()
  return id ? <AppointmentRequestScreen key={id} id={id} /> : null
}

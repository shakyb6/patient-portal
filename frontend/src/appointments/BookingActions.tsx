import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { ProposalDeadline, SlotDetails } from './AppointmentRequestDetails'
import { useProposalExpiry } from './useProposalExpiry'
import { appointmentSlotLabel } from './appointmentDisplay'
import { appointmentError, appointmentRequests, appointmentRequestsPath } from './appointmentRequests'
import type { AppointmentRequest, AppointmentSummary } from './appointmentRequests'

function CancelBookingForm({ request, busy, onConfirm, close }: {
  request: AppointmentRequest
  busy: boolean
  onConfirm: (reason: string) => void
  close: () => void
}) {
  const [reason, setReason] = useState('')
  const [error, setError] = useState('')

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!reason.trim()) {
      setError('Enter a cancellation reason.')
      return
    }
    onConfirm(reason.trim())
  }

  return (
    <form className="mt-3" onSubmit={submit}>
      <fieldset disabled={busy}>
        <legend className="h5">Cancel this booking</legend>
        {request.booking && <p>{appointmentSlotLabel(request.booking.slot)} (clinic time)</p>}
        <label className="form-label" htmlFor="cancellation-reason">Cancellation reason</label>
        <textarea className="form-control" id="cancellation-reason" rows={2} required value={reason}
          aria-invalid={error ? true : undefined} aria-describedby={error ? 'cancellation-error' : undefined}
          onChange={(event) => { setReason(event.target.value); setError('') }} />
        {error && <p id="cancellation-error" className="text-danger mt-2 mb-0" role="alert">{error}</p>}
        <div className="d-grid d-sm-flex gap-2 mt-3">
          <button type="submit" className="btn btn-danger">Confirm cancellation</button>
          <button type="button" className="btn btn-outline-secondary" onClick={close}>Keep appointment</button>
        </div>
      </fieldset>
    </form>
  )
}

function RescheduleBookingForm({ request, busy, onConfirm, close }: {
  request: AppointmentRequest
  busy: boolean
  onConfirm: (replacement: AppointmentRequest) => void
  close: () => void
}) {
  const [candidates, setCandidates] = useState<AppointmentSummary[] | null>(null)
  const [listError, setListError] = useState('')
  const [loadAttempt, setLoadAttempt] = useState(0)
  const [selectedId, setSelectedId] = useState('')
  const [selected, setSelected] = useState<AppointmentRequest | null>(null)
  const [selectionError, setSelectionError] = useState('')
  const visitType = request.intake?.visitType
  const originalId = request.appointmentId
  const replacementExpired = useProposalExpiry(selected?.proposal?.holdExpiresAt)

  useEffect(() => {
    const active = new AbortController()
    appointmentRequests.list(active.signal).then((requests) => {
      if (active.signal.aborted) return
      setCandidates(requests.filter((candidate) => candidate.appointmentId !== originalId
        && candidate.visitType === visitType && candidate.status === 'AWAITING_PATIENT_RESPONSE' && candidate.proposal))
    }).catch((error: unknown) => {
      if (!active.signal.aborted) setListError(appointmentError(error))
    })
    return () => active.abort()
  }, [originalId, visitType, loadAttempt])

  useEffect(() => {
    if (!selectedId) return
    const active = new AbortController()
    appointmentRequests.read(selectedId, active.signal).then((result) => {
      if (active.signal.aborted) return
      if (result.status === 'AWAITING_PATIENT_RESPONSE' && result.proposal && result.intake?.visitType === visitType) {
        setSelected(result)
      } else {
        setSelectionError('This request no longer has a replacement proposal. Choose another request.')
      }
    }).catch((error: unknown) => {
      if (!active.signal.aborted) setSelectionError(appointmentError(error))
    })
    return () => active.abort()
  }, [selectedId, visitType])

  function select(id: string) {
    setSelected(null)
    setSelectionError('')
    setSelectedId(id)
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (selected && !busy && !replacementExpired) onConfirm(selected)
  }

  return (
    <form className="mt-3" onSubmit={submit}>
      <fieldset disabled={busy}>
        <legend className="h5">Reschedule this booking</legend>
        <p>Your current booking stays in place until the replacement is confirmed.</p>
        {listError && (
          <div className="alert alert-danger">
            <p role="alert">{listError}</p>
            <button className="btn btn-outline-secondary" type="button" onClick={() => {
              setListError('')
              setLoadAttempt((attempt) => attempt + 1)
            }}>Retry loading proposals</button>
          </div>
        )}
        {!candidates && !listError && <p role="status">Loading replacement proposals…</p>}
        {candidates?.length === 0 && (
          <p>You have no proposals for this visit type. <Link to={appointmentRequestsPath}>Open appointment requests</Link> to start one.</p>
        )}
        {candidates && candidates.length > 0 && (
          <>
            <label className="form-label" htmlFor="replacement-proposal">Replacement proposal</label>
            <select className="form-select" id="replacement-proposal" value={selectedId}
              onChange={(event) => select(event.target.value)}>
              <option value="">Choose a proposal</option>
              {candidates.map(({ appointmentId, requestReference, proposal }) => proposal && (
                <option key={appointmentId} value={appointmentId}>
                  {appointmentSlotLabel(proposal)}{requestReference ? ` · ${requestReference}` : ''}
                </option>
              ))}
            </select>
            {selectedId && !selected && !selectionError && <p role="status" className="mt-3">Loading proposal details…</p>}
            {selectionError && <p role="alert" className="alert alert-danger mt-3">{selectionError}</p>}
            {selected?.proposal && request.booking && (
              <div className="row gy-3 mt-2">
                <section className="col-md-6">
                  <h3 className="h6">Current booking</h3>
                  <SlotDetails slot={request.booking.slot} />
                </section>
                <section className="col-md-6">
                  <h3 className="h6">Proposed replacement</h3>
                  <SlotDetails slot={selected.proposal} />
                  <ProposalDeadline slot={selected.proposal} expired={replacementExpired} />
                </section>
              </div>
            )}
          </>
        )}
        <div className="d-grid d-sm-flex gap-2 mt-3">
          <button type="submit" className="btn btn-primary" disabled={!selected || replacementExpired}>Confirm reschedule</button>
          <button type="button" className="btn btn-outline-secondary" onClick={close}>Keep appointment</button>
        </div>
      </fieldset>
    </form>
  )
}

export function BookingActions({ request, busy, onCancel, onReschedule }: {
  request: AppointmentRequest
  busy: boolean
  onCancel: (reason: string) => void
  onReschedule: (replacement: AppointmentRequest) => void
}) {
  const [upcoming, setUpcoming] = useState<boolean | null>(null)
  const [error, setError] = useState('')
  const [loadAttempt, setLoadAttempt] = useState(0)
  const [mode, setMode] = useState<'cancel' | 'reschedule' | null>(null)
  const heading = useRef<HTMLHeadingElement>(null)
  const id = request.appointmentId

  useEffect(() => heading.current?.focus(), [mode])

  useEffect(() => {
    const active = new AbortController()
    appointmentRequests.bookings('upcoming', active.signal).then((bookings) => {
      if (!active.signal.aborted) setUpcoming(bookings.some((booking) => booking.appointmentId === id))
    }).catch((error: unknown) => {
      if (!active.signal.aborted) setError(appointmentError(error))
    })
    return () => active.abort()
  }, [id, loadAttempt])

  if (error) return (
    <div className="alert alert-danger">
      <p role="alert">{error}</p>
      <button type="button" className="btn btn-outline-secondary" disabled={busy} onClick={() => {
        setError('')
        setLoadAttempt((attempt) => attempt + 1)
      }}>Retry checking booking</button>
    </div>
  )
  if (upcoming === null) return <p role="status">Checking booking status…</p>
  if (!upcoming) return null

  return (
    <section className="portal-section mb-4" aria-labelledby="booking-actions-title">
      <h2 id="booking-actions-title" className="h5" tabIndex={-1} ref={heading}>Manage appointment</h2>
      {mode === null && (
        <div className="d-grid d-sm-flex gap-2">
          <button className="btn btn-outline-primary" type="button" disabled={busy} onClick={() => setMode('reschedule')}>
            Reschedule appointment
          </button>
          <button className="btn btn-outline-danger" type="button" disabled={busy} onClick={() => setMode('cancel')}>
            Cancel appointment
          </button>
        </div>
      )}
      {mode === 'cancel' && <CancelBookingForm request={request} busy={busy} onConfirm={onCancel} close={() => setMode(null)} />}
      {mode === 'reschedule' && <RescheduleBookingForm request={request} busy={busy} onConfirm={onReschedule} close={() => setMode(null)} />}
    </section>
  )
}

import { useEffect, useRef } from 'react'
import { Link } from 'react-router-dom'
import { appointmentSlotLabel, clinicDate, clinicDateTime, clinicTime } from './appointmentDisplay'
import { appointmentPath, usesTriage, visitTypes } from './appointmentRequests'
import type { AppointmentRequest, AppointmentSlot, ProposalAction, ValidationError } from './appointmentRequests'
import { EmergencyGuidance } from './AppointmentDraftForm'
import { useProposalExpiry } from './useProposalExpiry'

export function ValidationSummary({ errors }: { errors: ValidationError[] }) {
  const summary = useRef<HTMLElement>(null)

  useEffect(() => {
    if (errors.length) summary.current?.focus()
  }, [errors])

  if (!errors.length) return null

  return (
    <section ref={summary} tabIndex={-1} className="alert alert-danger" aria-labelledby="validation-title">
      <h2 id="validation-title" className="h5">Review this request</h2>
      <ul className="mb-0">
        {errors.map(({ field, message }, index) => <li key={`${field}-${index}`}>{message}</li>)}
      </ul>
    </section>
  )
}

export function SlotDetails({ slot }: { slot: AppointmentSlot }) {
  const resources = [
    ['Facility', slot.facilityName ?? slot.facilityId],
    ['Doctor', slot.doctorName ?? slot.doctorId],
    ['Nurse', slot.nurseName ?? slot.nurseId],
    ['Room', slot.roomName],
  ].filter(([, name]) => name)
  return (
    <>
      <p className="mb-2">
        {appointmentSlotLabel(slot)} (clinic time)
      </p>
      {resources.length > 0 && (
        <dl className="row mb-0">
          {resources.map(([label, name]) => (
            <div className="row g-0" key={label}>
              <dt className="col-sm-4">{label}</dt><dd className="col-sm-8 text-break">{name}</dd>
            </div>
          ))}
        </dl>
      )}
    </>
  )
}

export function ProposalOptions({ request, busy, respond }: {
  request: AppointmentRequest
  busy: boolean
  respond: (action: ProposalAction) => void
}) {
  const expired = useProposalExpiry(request.proposal?.holdExpiresAt)
  if (request.status === 'AWAITING_PATIENT_RESPONSE' && request.proposal) {
    return (
      <section className="border rounded-3 p-3 p-md-4 mb-4" aria-labelledby="proposal-title">
        <h2 id="proposal-title" className="h5">Proposed appointment</h2>
        <SlotDetails slot={request.proposal} />
        <ProposalDeadline slot={request.proposal} expired={expired} />
        <div className="d-grid d-sm-flex flex-wrap gap-2 mt-3">
          {expired ? (
            <button type="button" className="btn btn-primary" onClick={() => respond('alternative')} disabled={busy}>
              Request a fresh proposal
            </button>
          ) : (
            <>
              <button type="button" className="btn btn-primary" onClick={() => respond('accept')} disabled={busy}>Accept proposal</button>
              <button type="button" className="btn btn-outline-secondary" onClick={() => respond('reject')} disabled={busy}>Decline proposal</button>
            </>
          )}
        </div>
      </section>
    )
  }

  const visitType = request.intake?.visitType
  const validatedPlannedService = request.status === 'VALIDATED' && !!visitType && !usesTriage(visitType)
  if (request.status === 'PROPOSAL_REJECTED' || request.status === 'AWAITING_PROPOSAL' || validatedPlannedService) {
    return (
      <div className="d-grid d-sm-flex mb-4">
        <button type="button" className="btn btn-outline-secondary" onClick={() => respond('alternative')} disabled={busy}>
          Request an alternative
        </button>
      </div>
    )
  }

  return null
}

export function ProposalDeadline({ slot, expired }: { slot: AppointmentSlot; expired: boolean }) {
  if (!slot.holdExpiresAt) return null
  const deadline = new Date(slot.holdExpiresAt)
  return (
    <p role="status" className="mt-2 mb-0">
      {expired ? 'This temporary reservation has expired.' : <>Held until <time dateTime={slot.holdExpiresAt}>{deadline.toLocaleString()}</time> (your local time).</>}
    </p>
  )
}

export function BookingDetails({ request, originalId, detailPath = appointmentPath }: {
  request: Pick<AppointmentRequest, 'booking' | 'lifecycle'>
  originalId?: string
  detailPath?: (id: string) => string
}) {
  if (!request.booking) return null
  const { booking, lifecycle } = request
  const dates = [
    { label: 'Confirmed on', value: booking.confirmedAt },
    { label: 'Cancelled on', value: lifecycle?.cancelledAt },
    { label: 'Rescheduled on', value: lifecycle?.rescheduledAt },
    { label: 'Completed on', value: lifecycle?.completedAt },
    { label: 'No-show recorded on', value: lifecycle?.noShowMarkedAt },
  ].filter((date) => date.value)

  return (
    <section className="border rounded-3 p-3 p-md-4 mb-4" aria-labelledby="booking-title">
      <h2 id="booking-title" className="h5">Booked appointment</h2>
      <p>Booking number <strong className="text-break">{booking.appointmentNumber}</strong></p>
      <SlotDetails slot={booking.slot} />
      <dl className="row mb-0">
        {dates.map(({ label, value }) => value && (
          <div key={label} className="col-md-6">
            <dt>{label}</dt>
            <dd>{clinicDateTime(value)} (clinic time)</dd>
          </div>
        ))}
        {lifecycle?.cancellationReason && (
          <div className="col-12">
            <dt>Cancellation reason</dt>
            <dd className="text-break">{lifecycle.cancellationReason}</dd>
          </div>
        )}
      </dl>
      {lifecycle?.replacementAppointmentId && (
        <Link to={detailPath(lifecycle.replacementAppointmentId)}>View replacement appointment</Link>
      )}
      {originalId && (
        <Link className="d-block" to={detailPath(originalId)} state={{ bookingView: 'history' }}>View original appointment</Link>
      )}
    </section>
  )
}

function answer(value: boolean | null | undefined) {
  return value == null ? null : value ? 'Yes' : 'No'
}

function clinicalList(values: string[] | null | undefined) {
  return values == null ? null : values.length ? values.join(', ') : 'None'
}

interface SummaryValue {
  field: string
  label: string
  value: string | number | null | undefined
}

function DetailSection({ label, fields, errors, groupFields = [] }: {
  label: string
  fields: SummaryValue[]
  errors: ValidationError[]
  groupFields?: string[]
}) {
  const groupErrors = errors.filter((error) => groupFields.includes(error.field))
  return (
    <section className="border-top pt-3">
      <h2 className="h5">{label}</h2>
      {groupErrors.map(({ message }, index) => <p className="text-danger mb-2" key={index}>{message}</p>)}
      <dl className="row gy-3 mb-0">
        {fields.map(({ field, label, value }) => (
          <div className="col-md-4" key={field}>
            <dt>{label}</dt>
            <dd className="mb-0 text-break">{value ?? 'Unanswered'}</dd>
            {errors.filter((error) => error.field === field).map(({ message }, index) => (
              <dd className="text-danger mb-0" key={index}>{message}</dd>
            ))}
          </div>
        ))}
      </dl>
    </section>
  )
}

export function SavedRequest({ request }: { request: AppointmentRequest }) {
  const { intake, clinicalContext: clinical, preferences, triageConsent: consent, validationErrors: errors } = request
  const symptomBased = usesTriage(intake?.visitType)

  return (
    <div className="d-grid gap-4">
      <DetailSection label="Visit details" errors={errors} groupFields={['intake']} fields={[
        { field: 'visitType', label: 'Visit type', value: intake?.visitType && visitTypes[intake.visitType] },
        { field: 'reasonForVisit', label: 'Reason for visit', value: intake?.reasonForVisit },
      ]} />
      {symptomBased && !request.emergencyGuidance && <EmergencyGuidance />}
      {(symptomBased || clinical || intake?.symptoms || intake?.symptomDuration) && (
        <DetailSection label="Clinical information" errors={errors} groupFields={['clinicalContext']} fields={[
          { field: 'symptoms', label: 'Symptoms', value: intake?.symptoms },
          { field: 'symptomDuration', label: 'Symptom duration', value: intake?.symptomDuration },
          { field: 'age', label: 'Age', value: clinical?.age },
          { field: 'pregnant', label: 'Pregnant', value: answer(clinical?.pregnant) },
          { field: 'chronicConditions', label: 'Chronic conditions', value: clinicalList(clinical?.chronicConditions) },
          { field: 'takingMedication', label: 'Currently taking medication', value: answer(clinical?.takingMedication) },
          { field: 'currentMedications', label: 'Current medications', value: clinicalList(clinical?.currentMedications) },
          { field: 'allergies', label: 'Allergies', value: clinicalList(clinical?.allergies) },
        ]} />
      )}
      <DetailSection label="Preferred appointment time (clinic time)" errors={errors}
        groupFields={['preferences', 'preferredTime', 'timeSlot']} fields={[
          { field: 'preferredDate', label: 'Preferred date', value: preferences?.preferredDate && clinicDate(preferences.preferredDate) },
          { field: 'preferredStartTime', label: 'Available from', value: preferences?.preferredStartTime && clinicTime(preferences.preferredStartTime) },
          { field: 'preferredEndTime', label: 'Available to', value: preferences?.preferredEndTime && clinicTime(preferences.preferredEndTime) },
          ...(preferences?.preferredDoctorId
            ? [{ field: 'preferredDoctorId', label: 'Preferred doctor', value: preferences.preferredDoctorId }] : []),
          ...(preferences?.preferredFacilityId
            ? [{ field: 'preferredFacilityId', label: 'Preferred facility', value: preferences.preferredFacilityId }] : []),
        ]} />
      <DetailSection label="Confirmation and consent" errors={errors} groupFields={['triageConsent']} fields={[
        { field: 'informationConfirmed', label: 'Information confirmed', value: answer(consent?.informationConfirmed) },
        ...(symptomBased
          ? [{ field: 'automatedTriageAccepted', label: 'Automated urgency assessment consent', value: answer(consent?.automatedTriageAccepted) }] : []),
      ]} />
    </div>
  )
}

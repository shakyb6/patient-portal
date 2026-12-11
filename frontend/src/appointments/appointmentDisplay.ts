import type { AppointmentSlot } from './appointmentRequests'

const statusLabels: Record<string, string> = {
  DRAFT: 'Draft',
  SUBMITTED: 'Submitted',
  VALIDATED: 'Validated',
  INVALID: 'Needs correction',
  UNDER_TRIAGE: 'Under review',
  TRIAGE_PENDING: 'Pending review',
  REFERRED_TO_CLINICAL_STAFF: 'Referred to clinical staff',
  AWAITING_PROPOSAL: 'Awaiting a proposal',
  AWAITING_PATIENT_RESPONSE: 'Proposal ready',
  PROPOSAL_ACCEPTED: 'Proposal accepted',
  PROPOSAL_REJECTED: 'Proposal declined',
  CONFIRMED: 'Confirmed',
  CANCELLED: 'Cancelled',
  RESCHEDULED: 'Rescheduled',
  COMPLETED: 'Completed',
  NO_SHOW: 'No-show',
}

export function appointmentStatus(status: string) {
  return statusLabels[status] ?? status.toLowerCase().replaceAll('_', ' ')
}

const dateFormat = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeZone: 'UTC' })
const timeFormat = new Intl.DateTimeFormat(undefined, { timeStyle: 'short', timeZone: 'UTC' })

// Format the clinic's calendar values without shifting them to the browser's time zone.
export function clinicDate(date: string) {
  return dateFormat.format(new Date(`${date.slice(0, 10)}T00:00:00Z`))
}

export function clinicTime(time: string) {
  const localTime = time.includes('T') ? time.split('T')[1] : time
  return timeFormat.format(new Date(`2000-01-01T${localTime.slice(0, 5)}:00Z`))
}
export function clinicDateTime(value: string) {
  return `${clinicDate(value)}, ${clinicTime(value)}`
}

export function appointmentSlotLabel(slot: AppointmentSlot) {
  const sameDay = slot.startTime.slice(0, 10) === slot.endTime.slice(0, 10)
  const end = sameDay ? clinicTime(slot.endTime) : clinicDateTime(slot.endTime)
  return `${clinicDateTime(slot.startTime)} to ${end}`
}

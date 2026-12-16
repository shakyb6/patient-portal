import { StatusBadge } from '../components/PortalUi'
import { appointmentStatus } from './appointmentDisplay'
import { usesTriage } from './appointmentRequests'
import type { AppointmentRequest } from './appointmentRequests'

const attention = ['AWAITING_PATIENT_RESPONSE', 'TRIAGE_PENDING', 'AWAITING_PROPOSAL', 'PROPOSAL_REJECTED']
const danger = ['INVALID', 'REFERRED_TO_CLINICAL_STAFF']
const success = ['CONFIRMED', 'COMPLETED']

export function AppointmentStatus({ status }: { status: string }) {
  const tone = attention.includes(status) ? 'attention' : danger.includes(status) ? 'danger'
    : success.includes(status) ? 'success' : 'neutral'
  return <StatusBadge tone={tone}>{appointmentStatus(status)}</StatusBadge>
}

export function RequestProgress({ request, proposalExpired }: {
  request: AppointmentRequest
  proposalExpired: boolean
}) {
  const visitType = request.intake?.visitType
  const steps = ['Request', 'Clinic review', 'Appointment offer', 'Booking']
  const status = request.status
  const current = ['DRAFT', 'INVALID'].includes(status) ? 0
    : ['SUBMITTED', 'VALIDATED', 'UNDER_TRIAGE', 'TRIAGE_PENDING', 'REFERRED_TO_CLINICAL_STAFF'].includes(status) ? 1
      : request.booking ? 3 : 2
  const next: Record<string, string> = {
    DRAFT: 'Complete and submit your request, or save it to finish later.',
    INVALID: 'Reopen the draft to correct the items listed below.',
    SUBMITTED: 'The clinic is checking the information in your request.',
    VALIDATED: 'The information in your request has been checked.',
    UNDER_TRIAGE: 'Your request is being assessed.',
    TRIAGE_PENDING: 'Your request is awaiting staff review.',
    REFERRED_TO_CLINICAL_STAFF: 'Your request has been referred to clinical staff.',
    AWAITING_PROPOSAL: 'A time has not been offered yet. You can ask for an alternative below.',
    AWAITING_PATIENT_RESPONSE: proposalExpired
      ? 'This offer expired. Request a fresh proposal below.'
      : 'Review the appointment offer and respond before the hold expires.',
    PROPOSAL_ACCEPTED: 'Confirming your appointment.',
    PROPOSAL_REJECTED: 'You can ask for another appointment time.',
    CONFIRMED: 'Your appointment is booked. The booking details are below.',
    CANCELLED: 'This booking has been cancelled.',
    RESCHEDULED: 'This booking has been replaced. See the replacement details below.',
    COMPLETED: 'This appointment is recorded as completed.',
    NO_SHOW: 'This appointment is recorded as a no-show.',
  }
  return (
    <section className="portal-section portal-section-accent mb-4" aria-labelledby="request-progress-title">
      <h2 className="h6 mb-2" id="request-progress-title">Appointment progress</h2>
      <ol className="request-progress list-unstyled mb-2">
        {steps.map((step, index) => <li key={step} aria-current={index === current ? 'step' : undefined}>
          {step}
        </li>)}
      </ol>
      <p className="mb-0">
        {status === 'VALIDATED' && visitType && !usesTriage(visitType)
          ? 'Your request is ready for scheduling. You can ask for an alternative below.'
          : next[status] ?? 'Review the latest status and details below.'}
      </p>
    </section>
  )
}

import { isAxiosError } from 'axios'
import { api } from '../auth/api'

export const appointmentRequestsPath = '/patient/appointments'
const endpoint = appointmentRequestsPath
export const bookingPaths = {
  upcoming: `${appointmentRequestsPath}/upcoming`,
  history: `${appointmentRequestsPath}/history`,
}
export type BookingList = keyof typeof bookingPaths

export const visitTypes = {
  CONSULTATION: 'Consultation',
  FOLLOW_UP: 'Follow-up',
  LAB: 'Lab test',
  IMMUNIZATION: 'Immunization',
  PROCEDURE: 'Procedure',
}

export type VisitType = keyof typeof visitTypes

export function usesTriage(visitType: VisitType | null | undefined) {
  return visitType === 'CONSULTATION' || visitType === 'FOLLOW_UP'
}

export interface Intake {
  visitType: VisitType | null
  reasonForVisit: string | null
  symptoms: string | null
  symptomDuration: string | null
}

export interface ClinicalContext {
  age: number | null
  pregnant: boolean | null
  chronicConditions: string[] | null
  takingMedication: boolean | null
  currentMedications: string[] | null
  allergies: string[] | null
}

export interface Preferences {
  preferredDoctorId: string | null
  preferredFacilityId: string | null
  preferredDate: string | null
  preferredStartTime: string | null
  preferredEndTime: string | null
}

export interface Consent {
  automatedTriageAccepted: boolean | null
  informationConfirmed: boolean | null
}

export interface DraftFields {
  intake: Intake | null
  clinicalContext: ClinicalContext | null
  preferences: Preferences | null
  resourceRequirements: { requiredResources: string[] | null } | null
  triageConsent: Consent | null
}

export interface ValidationError {
  field: string
  message: string
}

export interface AppointmentSlot {
  startTime: string
  endTime: string
  facilityId?: string
  doctorId?: string
  nurseId?: string
  facilityName?: string
  doctorName?: string
  nurseName?: string
  roomName?: string
  holdExpiresAt?: string
}

interface RequestState {
  appointmentId: string
  requestReference: string | null
  status: string
  updatedAt: string
  canDeleteDraft: boolean
  proposal?: AppointmentSlot
  booking?: { appointmentNumber: string; confirmedAt: string; slot: AppointmentSlot }
}

export interface AppointmentSummary extends RequestState {
  visitType: VisitType | null
}

export interface AppointmentRequest extends RequestState, DraftFields {
  validationErrors: ValidationError[]
  emergencyGuidance?: { message: string }
  lifecycle?: {
    cancellationReason?: string
    cancelledAt?: string
    replacementAppointmentId?: string
    rescheduledAt?: string
    completedAt?: string
    noShowMarkedAt?: string
  }
  originalAppointmentId?: string
}

export type ProposalAction = 'accept' | 'reject' | 'alternative'

export function appointmentPath(id: string) {
  return `${appointmentRequestsPath}/${encodeURIComponent(id)}`
}

export const appointmentRequests = {
  async list(signal: AbortSignal) {
    return (await api.get<AppointmentSummary[]>(endpoint, { signal })).data
  },
  async bookings(view: BookingList, signal: AbortSignal) {
    return (await api.get<AppointmentRequest[]>(bookingPaths[view], { signal })).data
  },
  async create() {
    return (await api.post<AppointmentRequest>(endpoint)).data
  },
  async read(id: string, signal?: AbortSignal) {
    return (await api.get<AppointmentRequest>(`${endpoint}/${encodeURIComponent(id)}`, { signal })).data
  },
  async save(id: string, draft: DraftFields) {
    return (await api.put<AppointmentRequest>(`${endpoint}/${encodeURIComponent(id)}`, draft)).data
  },
  async deleteDraft(request: Pick<RequestState, 'appointmentId' | 'updatedAt'>, signal: AbortSignal) {
    await api.delete(appointmentPath(request.appointmentId), {
      params: { expectedUpdatedAt: request.updatedAt }, signal,
    })
  },
  async changeStatus(id: string, action: 'submit' | 'reopen') {
    return (await api.post<AppointmentRequest>(`${endpoint}/${encodeURIComponent(id)}/${action}`)).data
  },
  async recordEmergencyGuidancePresentation(id: string) {
    await api.post(`${endpoint}/${encodeURIComponent(id)}/emergency-guidance/presented`)
  },
  async respond(request: AppointmentRequest, action: ProposalAction) {
    return (await api.post<AppointmentRequest>(
      `${endpoint}/${encodeURIComponent(request.appointmentId)}/proposal/${action}`,
      { expectedUpdatedAt: request.updatedAt },
    )).data
  },
  async cancel(request: AppointmentRequest, reason: string) {
    return (await api.post<AppointmentRequest>(`${appointmentPath(request.appointmentId)}/cancel`, {
      expectedUpdatedAt: request.updatedAt, reason,
    })).data
  },
  async reschedule(request: AppointmentRequest, replacement: AppointmentRequest) {
    return (await api.post<AppointmentRequest>(`${appointmentPath(request.appointmentId)}/reschedule`, {
      expectedUpdatedAt: request.updatedAt,
      replacementAppointmentId: replacement.appointmentId,
      replacementExpectedUpdatedAt: replacement.updatedAt,
    })).data
  },
}

export function appointmentHttpStatus(error: unknown) {
  return isAxiosError(error) ? error.response?.status : undefined
}

export function appointmentError(error: unknown) {
  if (!isAxiosError<{ message?: string }>(error)) return 'Something went wrong. Please try again.'

  const status = error.response?.status
  const message = error.response?.data?.message
  switch (status) {
    case 400: return message || 'Check the request details and try again.'
    case 401: return 'Your session ended. Please sign in again.'
    case 403: return 'You do not have permission to access this request.'
    case 404: return 'Appointment request not found.'
    case 409: return message || 'The request has changed.'
    default: return 'Could not reach the appointment service. Please try again.'
  }
}

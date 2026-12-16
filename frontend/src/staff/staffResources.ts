import { api } from '../auth/api'
import type { AppointmentRequest, AppointmentSummary, ValidationError } from '../appointments/appointmentRequests'
import type { InsuranceSummary } from '../patient/patientResources'

export const staffPaths = { home: '/staff', appointments: '/staff/appointments', insurance: '/staff/insurance' }
export const staffPageSize = 25

export interface StaffPage<T> {
  items: T[]
  page: number
  size: number
  totalItems: number
}

export interface StaffCounts {
  total: number
  countsByStatus: Record<string, number>
}

export type StaffAppointmentSummary = AppointmentSummary & {
  patientId: string
  patientName?: string
}

export interface StaffAppointment {
  appointment: StaffAppointmentSummary & { createdAt: string; submittedAt: string }
  validationErrors: ValidationError[]
  lifecycle?: AppointmentRequest['lifecycle']
  safetyReferral?: {
    decision: string
    reasonCode: string
    criterionId: string
    criterionVersion: string
    decidedAt: string
    referredAt: string
    guidancePresentedAt: string | null
  }
}

export interface TriageAssessment {
  assessmentId: string
  status: string
  urgencyScore?: number
  urgencyBand?: string
  auditHistory: { event: string; occurredAt: string; reasonCode?: string }[]
}

export function staffRecordPath(base: string, id: string) {
  return `${base}/${encodeURIComponent(id)}`
}

export async function retryTriage(path: string, expectedUpdatedAt: string) {
  return (await api.post<{ appointment: StaffAppointment; assessments: TriageAssessment[] }>(
    `${path}/triage/retry`, { expectedUpdatedAt },
  )).data
}

export async function recordAttendance(path: string, action: 'complete' | 'no-show', expectedUpdatedAt: string) {
  return (await api.post<AppointmentRequest>(`${path}/${action}`, { expectedUpdatedAt })).data
}

export async function recordInsuranceDecision(path: string, status: 'VERIFIED' | 'REJECTED', rejectionReason?: string) {
  return (await api.post<InsuranceSummary>(`${path}/decision`, { status, rejectionReason })).data
}

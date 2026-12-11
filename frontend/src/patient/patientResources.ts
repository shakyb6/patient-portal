import { isAxiosError } from 'axios'
import type { AxiosResponseHeaders } from 'axios'
import { api } from '../auth/api'

export const patientPaths = {
  profile: '/patient/profile',
  insurance: '/patient/insurance',
  bills: '/patient/bills',
  labReports: '/patient/lab-reports',
  notifications: '/patient/notifications',
}

export function recordPath(base: string, id: string) {
  return `${base}/${encodeURIComponent(id)}`
}

export interface Address {
  addressLine1: string
  addressLine2: string | null
  city: string
  state: string
  postalCode: string
  country: string
}

export interface EmergencyContact {
  contactName: string
  relationship: string
  phoneNumber: string
}

export interface ContactUpdate {
  phoneNumber: string
  address: Address
  emergencyContact: EmergencyContact
}

export interface PatientProfile {
  patientId: string
  fullName: string
  email: string
  phoneNumber: string | null
  address: Address | null
  emergencyContact: EmergencyContact | null
}

export type InsuranceStatus = 'PENDING_REVIEW' | 'VERIFIED' | 'REJECTED'

export const insuranceLabels: Record<InsuranceStatus, string> = {
  PENDING_REVIEW: 'Pending review',
  VERIFIED: 'Verified',
  REJECTED: 'Rejected',
}

export interface InsuranceSummary {
  insuranceId: string
  insurerName: string
  status: InsuranceStatus
  submittedAt: string
  reviewedAt: string | null
  rejectionReason: string | null
}

export interface InsuranceDetails extends InsuranceSummary {
  memberNumber: string
  groupNumber: string | null
}

export interface InsuranceSubmission {
  insurerName: string
  memberNumber: string
  groupNumber: string | null
}

export interface Bill {
  billId: string
  reference: string
  issuedOn: string
  description: string
  amountDue: string
  currency: string
}

export interface LabReportSummary {
  reportId: string
  reference: string
  title: string
  reportedOn: string
}

export interface LabReport extends LabReportSummary {
  resultText: string
}

type NotificationType = 'APPOINTMENT_REMINDER' | 'APPOINTMENT_CONFIRMED' | 'APPOINTMENT_CANCELLED'
  | 'APPOINTMENT_RESCHEDULED' | 'INSURANCE_VERIFIED' | 'INSURANCE_REJECTED'

export interface PatientNotification {
  notificationId: string
  type: NotificationType
  sourceId: string
  createdAt: string
  title: string
  bookedStart?: string
  replacementAppointmentId?: string
}

export interface NotificationPage {
  items: PatientNotification[]
  page: number
  size: number
  totalItems: number
}

function parseBillResponse(body: unknown, _headers: AxiosResponseHeaders, status?: number) {
  if (typeof body !== 'string' || !body.trim()) return body
  // Quote amount tokens before parsing. Consume other JSON strings as a whole so descriptions stay untouched.
  const billTokens = /("amountDue"\s*:\s*)(\d+(?:\.\d+)?)|"(?:[^"\\]|\\[\s\S])*"/g
  try {
    return JSON.parse(body.replace(billTokens, (token, field, amount) => field ? `${field}"${amount}"` : token))
  } catch (error) {
    if (status && status >= 400) return body
    throw error
  }
}

export async function readPatientResource<T>(path: string, signal: AbortSignal) {
  const isBill = path === patientPaths.bills || path.startsWith(`${patientPaths.bills}/`)
  const { data } = await api.get<T>(path, {
    signal,
    ...(isBill ? { responseType: 'text', transformResponse: [parseBillResponse] } : {}),
  })
  return data
}

export async function updateContact(contact: ContactUpdate) {
  return (await api.put<PatientProfile>(patientPaths.profile, contact)).data
}

export async function submitInsurance(submission: InsuranceSubmission) {
  return (await api.post<InsuranceSummary>(patientPaths.insurance, submission)).data
}

export function patientResourceError(error: unknown) {
  if (!isAxiosError<{ message?: string }>(error)) return 'Something went wrong. Please try again.'
  const status = error.response?.status
  switch (status) {
    case 400: return error.response?.data?.message || 'Check the information you entered and try again.'
    case 401: return 'Your session ended. Please sign in again.'
    case 403: return 'You do not have permission to access this information.'
    case 404: return 'This record could not be found.'
    case 409: return 'This record has changed. Refresh the page and try again.'
    default: return 'Could not reach the portal. Please try again.'
  }
}

export function formText(form: FormData, field: string) {
  return String(form.get(field) ?? '').trim()
}

const instantFormat = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' })

export function formatInstant(value: string) {
  return instantFormat.format(new Date(value))
}

export function billAmount({ amountDue, currency }: Bill) {
  const [whole, cents = ''] = amountDue.split('.')
  return `${currency} ${whole}.${cents.padEnd(2, '0')}`
}

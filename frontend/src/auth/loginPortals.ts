import type { Role } from './api'

export const loginPortals = {
  patient: {
    path: '/login/patient',
    label: 'Patient sign-in',
    roles: ['PATIENT'],
  },
  staff: {
    path: '/login/staff',
    label: 'Staff sign-in',
    roles: ['OFFICE_STAFF', 'ADMIN'],
  },
} satisfies Record<string, { path: string; label: string; roles: Role[] }>

export type LoginPortal = keyof typeof loginPortals

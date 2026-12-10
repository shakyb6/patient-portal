import axios from 'axios'

export const api = axios.create({ baseURL: '/api', allowAbsoluteUrls: false })

export type Role = 'PATIENT' | 'OFFICE_STAFF' | 'ADMIN'

export interface CurrentUser {
  accountId: string
  holderType: 'PATIENT' | 'STAFF'
  holderId: string
  roles: Role[]
  message: string
}

export interface AccessTokenResponse {
  accessToken: string
  tokenType: 'Bearer'
  expiresIn: number
}

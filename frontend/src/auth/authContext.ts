import { createContext, useContext } from 'react'
import type { CurrentUser } from './api'
import type { LoginPortal } from './loginPortals'

interface AuthContextValue {
  user: CurrentUser | null
  loginPortal: LoginPortal | null
  signIn: (portal: LoginPortal, email: string, password: string, signal: AbortSignal) => Promise<boolean>
  signOut: () => void
  notice: string
  dismissNotice: () => void
}

export const AuthContext = createContext<AuthContextValue | null>(null)

export function useAuth() {
  const auth = useContext(AuthContext)
  if (!auth) throw new Error('AuthProvider is required')
  return auth
}

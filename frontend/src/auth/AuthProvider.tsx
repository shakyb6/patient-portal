import { useEffect, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { isAxiosError } from 'axios'
import { api } from './api'
import type { AccessTokenResponse, CurrentUser } from './api'
import { AuthContext } from './authContext'
import { loginPortals } from './loginPortals'
import type { LoginPortal } from './loginPortals'

interface Session {
  token: string
  expiresAt: number
  user: CurrentUser
}

function tokenExpiration(token: string) {
  const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
  const { exp } = JSON.parse(atob(payload))
  if (!Number.isFinite(exp)) throw new Error('The sign-in response is invalid.')
  return exp * 1000
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(null)
  const [loginPortal, setLoginPortal] = useState<LoginPortal | null>(null)
  const [notice, setNotice] = useState('')
  const activeSession = useRef<Session | null>(null)

  function endSession(message = '') {
    activeSession.current = null
    setSession(null)
    setNotice(message)
  }

  useEffect(() => {
    const request = api.interceptors.request.use((config) => {
      const active = activeSession.current
      if (!active || config.url === '/auth/login') return config

      if (Date.now() >= active.expiresAt) {
        endSession('Your session expired. Please sign in again.')
        return Promise.reject(new Error('Your session expired.'))
      }

      config.headers.set('Authorization', `Bearer ${active.token}`, false)
      return config
    })

    const response = api.interceptors.response.use(undefined, (error: unknown) => {
      const active = activeSession.current
      if (active && isAxiosError(error)
        && error.config?.headers.get('Authorization') === `Bearer ${active.token}`) {
        if (error.response?.status === 401) {
          endSession('Your session ended. Please sign in again.')
        } else if (error.response?.status === 403) {
          setNotice('Access denied. Your account does not have permission for that request.')
        }
      }

      return Promise.reject(error)
    })

    return () => {
      api.interceptors.request.eject(request)
      api.interceptors.response.eject(response)
    }
  }, [])

  useEffect(() => {
    if (!session) return

    let timer: number
    function checkExpiration() {
      window.clearTimeout(timer)
      if (!session || activeSession.current !== session) return

      const remaining = session.expiresAt - Date.now()
      if (remaining <= 0) {
        endSession('Your session expired. Please sign in again.')
      } else {
        timer = window.setTimeout(checkExpiration, remaining)
      }
    }

    checkExpiration()
    document.addEventListener('visibilitychange', checkExpiration)
    return () => {
      window.clearTimeout(timer)
      document.removeEventListener('visibilitychange', checkExpiration)
    }
  }, [session])

  async function signIn(portal: LoginPortal, email: string, password: string, signal: AbortSignal) {
    setNotice('')
    const { data: { accessToken } } = await api.post<AccessTokenResponse>('/auth/login', { email, password }, { signal })
    const expiresAt = tokenExpiration(accessToken)
    const { data: user } = await api.get<CurrentUser>('/auth/me', {
      headers: { Authorization: `Bearer ${accessToken}` },
      signal,
    })

    signal.throwIfAborted()
    if (!loginPortals[portal].roles.some((role) => user.roles.includes(role))) return false
    if (Date.now() >= expiresAt) throw new Error('The sign-in request expired.')

    const nextSession = { token: accessToken, expiresAt, user }
    activeSession.current = nextSession
    setSession(nextSession)
    setLoginPortal(portal)
    return true
  }

  return (
    <AuthContext.Provider value={{
      user: session?.user ?? null,
      loginPortal,
      signIn,
      signOut: () => endSession(),
      notice,
      dismissNotice: () => setNotice(''),
    }}>
      {children}
    </AuthContext.Provider>
  )
}

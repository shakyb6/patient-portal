import { useLayoutEffect, useRef, useState } from 'react'
import type { FormEvent, MouseEvent } from 'react'
import { isAxiosError } from 'axios'
import { Link } from 'react-router-dom'
import { useAuth } from './authContext'
import { loginPortals } from './loginPortals'
import type { LoginPortal } from './loginPortals'

function signInError(error: unknown) {
  if (!isAxiosError(error)) return 'Sign-in could not be completed. Please try again.'

  switch (error.response?.status) {
    case 400: return 'Enter a valid email address and password.'
    case 401:
      return error.config?.url === '/auth/login'
        ? 'Sign-in failed. Check your email address and password.'
        : 'Your session could not be verified. Please try signing in again.'
    case 403: return 'Access denied. Your account does not have permission to sign in.'
    default: return 'Could not reach the portal. Please try again.'
  }
}

export function SignIn({ portal }: { portal: LoginPortal }) {
  const { signIn, notice } = useAuth()
  const [error, setError] = useState('')
  const [pending, setPending] = useState(false)
  const attempt = useRef<AbortController | null>(null)
  const currentPortal = loginPortals[portal]
  const otherPortal = loginPortals[portal === 'patient' ? 'staff' : 'patient']

  useLayoutEffect(() => () => attempt.current?.abort(), [])

  function cancelBeforeSwitch(event: MouseEvent<HTMLAnchorElement>) {
    if (event.button === 0 && !event.altKey && !event.ctrlKey && !event.metaKey && !event.shiftKey) {
      attempt.current?.abort()
    }
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (attempt.current) return

    const values = new FormData(event.currentTarget)
    const email = String(values.get('email')).trim()
    const password = String(values.get('password'))
    const controller = new AbortController()
    attempt.current = controller
    setError('')
    setPending(true)

    try {
      const accepted = await signIn(portal, email, password, controller.signal)
      if (!accepted) setError(`This account cannot sign in here. Use ${otherPortal.label.toLowerCase()}.`)
    } catch (error) {
      if (!controller.signal.aborted) setError(signInError(error))
    } finally {
      attempt.current = null
      if (!controller.signal.aborted) setPending(false)
    }
  }

  return (
    <section className="portal-surface sign-in-card" aria-labelledby="sign-in-title">
      <h1 id="sign-in-title">{currentPortal.label}</h1>
      {notice && <p className="alert alert-info" role="status">{notice}</p>}
      {error && <p className="alert alert-danger" role="alert">{error}</p>}
      <form onSubmit={submit} aria-busy={pending}>
        <div className="mb-3">
          <label className="form-label" htmlFor="email">Email address</label>
          <input className="form-control" id="email" name="email" type="email" autoComplete="username" required />
        </div>
        <div className="mb-4">
          <label className="form-label" htmlFor="password">Password</label>
          <input className="form-control" id="password" name="password" type="password" autoComplete="current-password" required />
        </div>
        <button className="btn btn-primary w-100" type="submit" disabled={pending}>
          {pending ? 'Signing in…' : 'Sign in'}
        </button>
      </form>
      <p className="mt-4 mb-0 text-center">
        <Link to={otherPortal.path} onClick={cancelBeforeSwitch}>{otherPortal.label}</Link>
      </p>
    </section>
  )
}

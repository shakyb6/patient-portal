import { useLayoutEffect, useRef, useState } from 'react'
import { patientResourceError } from './patientResources'

export function usePatientWrite() {
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')
  const active = useRef<AbortController | null>(null)
  const writing = useRef(false)

  useLayoutEffect(() => {
    const scope = new AbortController()
    active.current = scope
    return () => scope.abort()
  }, [])

  async function write<T>(save: () => Promise<T>, onSaved: (data: T) => void, onFailure?: (error: unknown) => void) {
    const scope = active.current
    if (!scope || scope.signal.aborted || writing.current) return
    writing.current = true
    setPending(true)
    setError('')
    try {
      const data = await save()
      if (!scope.signal.aborted) onSaved(data)
    } catch (error) {
      if (!scope.signal.aborted) {
        setError(patientResourceError(error))
        onFailure?.(error)
      }
    } finally {
      writing.current = false
      if (!scope.signal.aborted) setPending(false)
    }
  }

  return { pending, error, write }
}

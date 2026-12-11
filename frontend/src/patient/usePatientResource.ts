import { useEffect, useState } from 'react'
import { patientResourceError, readPatientResource } from './patientResources'

type ReadResult<T> = {
  path: string
  attempt: number
} & ({ data: T; error?: never } | { data?: never; error: string })

export function usePatientResource<T>(path: string) {
  const [attempt, setAttempt] = useState(0)
  const [result, setResult] = useState<ReadResult<T> | null>(null)
  const current = result?.path === path && result.attempt === attempt ? result : null

  useEffect(() => {
    const controller = new AbortController()
    readPatientResource<T>(path, controller.signal).then((data) => {
      if (!controller.signal.aborted) setResult({ path, attempt, data })
    }).catch((error: unknown) => {
      if (!controller.signal.aborted) setResult({ path, attempt, error: patientResourceError(error) })
    })
    return () => controller.abort()
  }, [path, attempt])

  return {
    data: current?.data,
    error: current?.error,
    loading: current === null,
    retry: () => setAttempt((value) => value + 1),
    showSaved: (data: T) => setResult({ path, attempt, data }),
  }
}

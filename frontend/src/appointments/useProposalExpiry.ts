import { useEffect, useState } from 'react'

export function useProposalExpiry(deadline: string | undefined) {
  const [now, setNow] = useState(() => Date.now())
  const expiresAt = deadline ? Date.parse(deadline) : Number.POSITIVE_INFINITY

  useEffect(() => {
    if (!Number.isFinite(expiresAt) || now >= expiresAt) return
    const remaining = expiresAt - Date.now()
    const timer = window.setTimeout(() => setNow(Date.now()), Math.max(0, Math.min(remaining, 2_147_483_647)))
    return () => window.clearTimeout(timer)
  }, [expiresAt, now])

  return now >= expiresAt
}

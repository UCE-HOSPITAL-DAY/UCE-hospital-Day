import { useEffect, useState } from 'react'
import type { AdminClosedDay } from '@uce/shared'
import { apiClient } from '../api/client'
import { describeClosedDaysError } from '../components/admin/closed-day-errors'

export type ClosedDaysState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'success'; closedDays: AdminClosedDay[] }

/** The registered closed days and a function that requests them again (after an error or a change). */
export function useClosedDays(): [ClosedDaysState, () => void] {
  const [state, setState] = useState<ClosedDaysState>({ status: 'loading' })
  // Changing the attempt number runs the request again.
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    let active = true
    apiClient
      .getClosedDays()
      .then((closedDays) => {
        if (active) setState({ status: 'success', closedDays })
      })
      .catch((error: unknown) => {
        if (active) setState({ status: 'error', message: describeClosedDaysError(error) })
      })
    return () => {
      active = false
    }
  }, [attempt])

  function retry() {
    setState({ status: 'loading' })
    setAttempt((current) => current + 1)
  }

  return [state, retry]
}

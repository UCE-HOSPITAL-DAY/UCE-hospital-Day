import { useEffect, useState } from 'react'
import type { ScheduleBlock } from '@uce/shared'
import { apiClient } from '../api/client'
import { describeSchedulesError } from '../components/admin/schedule-errors'

export type SchedulesState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'success'; schedules: ScheduleBlock[] }

interface LoadedSchedules {
  professionalId: string
  attempt: number
  state: SchedulesState
}

/**
 * The weekly blocks of one professional, active or not, and a function that requests them again. A reply
 * for another professional or an earlier attempt is never returned.
 */
export function useProfessionalSchedules(professionalId: string): [SchedulesState, () => void] {
  const [loaded, setLoaded] = useState<LoadedSchedules | null>(null)
  // Changing the attempt number runs the request again (retry after an error or a saved change).
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    let active = true
    apiClient
      .getProfessionalSchedules(professionalId)
      .then((schedules) => {
        if (active) setLoaded({ professionalId, attempt, state: { status: 'success', schedules } })
      })
      .catch((error: unknown) => {
        if (active) {
          setLoaded({ professionalId, attempt, state: { status: 'error', message: describeSchedulesError(error) } })
        }
      })
    return () => {
      active = false
    }
  }, [professionalId, attempt])

  function retry() {
    setAttempt((current) => current + 1)
  }

  const current = loaded?.professionalId === professionalId && loaded.attempt === attempt
  return [current ? loaded.state : { status: 'loading' }, retry]
}

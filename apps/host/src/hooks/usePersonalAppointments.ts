import { useEffect, useState } from 'react'
import type { AppointmentHistory } from '@uce/shared'
import { apiClient } from '../api/client'
import { describeAppointmentsError } from '../components/appointments/appointment-errors'
import { historyPageSize } from '../config/appointments'

export type AppointmentsState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'success'; history: AppointmentHistory }

interface LoadedPage {
  page: number
  attempt: number
  state: AppointmentsState
}

/**
 * One page of the signed-in patient's appointments, the last known total of appointments and a
 * function that requests the page again. The total is kept while another page loads or fails. The page
 * is read from the server on every visit, so a rescheduled appointment shows its stored time, and a
 * reply for another page or an earlier attempt is never returned.
 */
export function usePersonalAppointments(page: number): [AppointmentsState, number, () => void] {
  const [loaded, setLoaded] = useState<LoadedPage | null>(null)
  const [totalItems, setTotalItems] = useState(0)
  // Changing the attempt number runs the request again (retry after an error).
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    let active = true
    apiClient
      .getMyAppointments(page, historyPageSize)
      .then((history) => {
        if (active) {
          setLoaded({ page, attempt, state: { status: 'success', history } })
          setTotalItems(history.totalItems)
        }
      })
      .catch((error: unknown) => {
        if (active) {
          setLoaded({ page, attempt, state: { status: 'error', message: describeAppointmentsError(error) } })
        }
      })
    return () => {
      active = false
    }
  }, [page, attempt])

  function retry() {
    setAttempt((current) => current + 1)
  }

  const current = loaded?.page === page && loaded.attempt === attempt
  return [current ? loaded.state : { status: 'loading' }, totalItems, retry]
}
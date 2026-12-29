import { useEffect, useState } from 'react'
import type { AppointmentSummary } from '@uce/shared'
import { apiClient } from '../api/client'
import { describeAgendaError } from '../components/agenda/agenda-errors'

export type AgendaState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'success'; appointments: AppointmentSummary[] }

interface LoadedDay {
  day: string
  attempt: number
  state: AgendaState
}

export interface ProfessionalAgenda {
  state: AgendaState
  /** Requests the day again, for example after an error. */
  retry: () => void
  /** Shows the stored version of one appointment, as the backend returned it after a change. */
  replace: (appointment: AppointmentSummary) => void
}

/**
 * The signed-in professional's appointments of one America/Guayaquil day (yyyy-MM-dd). The day is read
 * from the server on every visit, and a reply for another day or an earlier attempt is never returned.
 */
export function useProfessionalAgenda(day: string): ProfessionalAgenda {
  const [loaded, setLoaded] = useState<LoadedDay | null>(null)
  // Changing the attempt number runs the request again (retry after an error).
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    let active = true
    apiClient
      .getMyAgenda(day)
      .then((appointments) => {
        if (active) setLoaded({ day, attempt, state: { status: 'success', appointments } })
      })
      .catch((error: unknown) => {
        if (active) setLoaded({ day, attempt, state: { status: 'error', message: describeAgendaError(error) } })
      })
    return () => {
      active = false
    }
  }, [day, attempt])

  function retry() {
    setAttempt((current) => current + 1)
  }

  function replace(appointment: AppointmentSummary) {
    setLoaded((current) => {
      if (current?.state.status !== 'success') return current
      const appointments = current.state.appointments.map((item) =>
        item.appointmentId === appointment.appointmentId ? appointment : item,
      )
      return { ...current, state: { status: 'success', appointments } }
    })
  }

  const current = loaded?.day === day && loaded.attempt === attempt
  return { state: current ? loaded.state : { status: 'loading' }, retry, replace }
}

import { useEffect, useState } from 'react'
import type { AdminAppointmentFilter, AdminAppointmentPage } from '@uce/shared'
import { apiClient } from '../api/client'
import { describeAdminAppointmentsError } from '../components/admin/admin-appointment-errors'
import { adminAppointmentPageSize } from '../config/appointments'

export type AdminAppointmentsState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'success'; appointments: AdminAppointmentPage }

interface LoadedPage {
  key: string
  state: AdminAppointmentsState
}

/**
 * One page of the appointments that match the filter and a function that requests it again. A reply
 * for another filter, page or attempt is never returned.
 */
export function useAdminAppointments(
  filter: AdminAppointmentFilter,
  page: number,
): [AdminAppointmentsState, () => void] {
  const [loaded, setLoaded] = useState<LoadedPage | null>(null)
  // Changing the attempt number runs the request again (retry after an error or a cancellation).
  const [attempt, setAttempt] = useState(0)
  const { professionalId, careUnitId, date, status } = filter
  const key = JSON.stringify([professionalId, careUnitId, date, status, page, attempt])

  useEffect(() => {
    let active = true
    apiClient
      .getAdminAppointments({ professionalId, careUnitId, date, status }, page, adminAppointmentPageSize)
      .then((appointments) => {
        if (active) setLoaded({ key, state: { status: 'success', appointments } })
      })
      .catch((error: unknown) => {
        if (active) setLoaded({ key, state: { status: 'error', message: describeAdminAppointmentsError(error) } })
      })
    return () => {
      active = false
    }
  }, [professionalId, careUnitId, date, status, page, key])

  function retry() {
    setAttempt((current) => current + 1)
  }

  return [loaded?.key === key ? loaded.state : { status: 'loading' }, retry]
}

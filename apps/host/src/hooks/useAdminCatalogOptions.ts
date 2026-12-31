import { useEffect, useState } from 'react'
import type { AdminCareUnit, AdminProfessional } from '@uce/shared'
import { apiClient } from '../api/client'
import { describeAdminAppointmentsError } from '../components/admin/admin-appointment-errors'

/** The backend returns at most 50 items per page; the hospital has fewer units and professionals. */
const optionsPageSize = 50

export type CatalogOptionsState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'success'; units: AdminCareUnit[]; professionals: AdminProfessional[] }

/** Units and professionals, active or not, for the filters and the names of the appointment list. */
export function useAdminCatalogOptions(): [CatalogOptionsState, () => void] {
  const [state, setState] = useState<CatalogOptionsState>({ status: 'loading' })
  // Changing the attempt number runs the request again (retry after an error).
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    let active = true
    Promise.all([
      apiClient.getAdminCareUnits(0, optionsPageSize),
      apiClient.getAdminProfessionals(0, optionsPageSize),
    ])
      .then(([units, professionals]) => {
        if (active) setState({ status: 'success', units: units.items, professionals: professionals.items })
      })
      .catch((error: unknown) => {
        if (active) setState({ status: 'error', message: describeAdminAppointmentsError(error) })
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

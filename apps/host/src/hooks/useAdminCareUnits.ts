import { useEffect, useState } from 'react'
import type { AdminCareUnitPage } from '@uce/shared'
import { apiClient } from '../api/client'
import { describeCareUnitsError } from '../components/admin/care-unit-errors'
import { careUnitPageSize } from '../config/careUnits'

export type CareUnitsState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'success'; units: AdminCareUnitPage }

interface LoadedPage {
  page: number
  attempt: number
  state: CareUnitsState
}

/**
 * One page of the care units for the administrator, the last known total of units and a function that
 * requests the page again. The total is kept while another page loads or fails, and a reply for
 * another page or an earlier attempt is never returned.
 */
export function useAdminCareUnits(page: number): [CareUnitsState, number, () => void] {
  const [loaded, setLoaded] = useState<LoadedPage | null>(null)
  const [totalItems, setTotalItems] = useState(0)
  // Changing the attempt number runs the request again (retry after an error or a saved change).
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    let active = true
    apiClient
      .getAdminCareUnits(page, careUnitPageSize)
      .then((units) => {
        if (active) {
          setLoaded({ page, attempt, state: { status: 'success', units } })
          setTotalItems(units.totalItems)
        }
      })
      .catch((error: unknown) => {
        if (active) {
          setLoaded({ page, attempt, state: { status: 'error', message: describeCareUnitsError(error) } })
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

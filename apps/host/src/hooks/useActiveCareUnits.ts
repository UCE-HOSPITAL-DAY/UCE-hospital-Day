import { useEffect, useState } from 'react'
import type { CareUnit } from '@uce/shared'
import { apiClient } from '../api/client'
import { describeCatalogError } from '../components/catalog/catalog-errors'

export type ActiveCareUnitsState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'success'; units: CareUnit[] }

/** The active care units and a function that requests them again. */
export function useActiveCareUnits(): [ActiveCareUnitsState, () => void] {
  const [state, setState] = useState<ActiveCareUnitsState>({ status: 'loading' })
  // Changing the attempt number runs the request again (retry after an error).
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    let active = true
    apiClient
      .getCareUnits()
      .then((units) => {
        if (active) setState({ status: 'success', units })
      })
      .catch((error: unknown) => {
        if (active) setState({ status: 'error', message: describeCatalogError(error) })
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

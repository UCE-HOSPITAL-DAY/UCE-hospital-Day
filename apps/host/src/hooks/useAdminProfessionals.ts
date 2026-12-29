import { useEffect, useState } from 'react'
import type { AdminProfessionalPage } from '@uce/shared'
import { apiClient } from '../api/client'
import { describeProfessionalsError } from '../components/admin/professional-errors'
import { professionalPageSize } from '../config/professionals'

export type ProfessionalsState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'success'; professionals: AdminProfessionalPage }

interface LoadedPage {
  page: number
  attempt: number
  state: ProfessionalsState
}

/**
 * One page of the professionals for the administrator, the last known total of professionals and a
 * function that requests the page again. The total is kept while another page loads or fails, and a
 * reply for another page or an earlier attempt is never returned.
 */
export function useAdminProfessionals(page: number): [ProfessionalsState, number, () => void] {
  const [loaded, setLoaded] = useState<LoadedPage | null>(null)
  const [totalItems, setTotalItems] = useState(0)
  // Changing the attempt number runs the request again (retry after an error or a saved change).
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    let active = true
    apiClient
      .getAdminProfessionals(page, professionalPageSize)
      .then((professionals) => {
        if (active) {
          setLoaded({ page, attempt, state: { status: 'success', professionals } })
          setTotalItems(professionals.totalItems)
        }
      })
      .catch((error: unknown) => {
        if (active) {
          setLoaded({ page, attempt, state: { status: 'error', message: describeProfessionalsError(error) } })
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

import { useEffect, useState } from 'react'
import { ApiRequestError } from '@uce/shared'
import type { ProfessionalAvailability } from '@uce/shared'
import { apiClient } from '../api/client'
import { describeCatalogError } from '../components/catalog/catalog-errors'

export type AvailabilityState =
  | { status: 'idle' }
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'success'; availability: ProfessionalAvailability }

function describeAvailabilityError(error: unknown): string {
  if (error instanceof ApiRequestError && error.status === 404) {
    return 'El profesional ya no está disponible.'
  }
  return describeCatalogError(error)
}

/**
 * Free slots of a professional and a function that requests them again after an error. A reply
 * for a previously chosen professional is never returned.
 */
export function useProfessionalAvailability(
  professionalId: string | null,
): [AvailabilityState, () => void] {
  const [loaded, setLoaded] = useState<{ professionalId: string; state: AvailabilityState } | null>(
    null,
  )
  // Changing the attempt number runs the request again (retry after an error).
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    if (!professionalId) return
    let active = true
    apiClient
      .getProfessionalAvailability(professionalId)
      .then((availability) => {
        if (active) setLoaded({ professionalId, state: { status: 'success', availability } })
      })
      .catch((error: unknown) => {
        if (active) {
          setLoaded({
            professionalId,
            state: { status: 'error', message: describeAvailabilityError(error) },
          })
        }
      })
    return () => {
      active = false
    }
  }, [professionalId, attempt])

  function retry() {
    setLoaded(null)
    setAttempt((current) => current + 1)
  }

  if (!professionalId) return [{ status: 'idle' }, retry]
  return [loaded?.professionalId === professionalId ? loaded.state : { status: 'loading' }, retry]
}
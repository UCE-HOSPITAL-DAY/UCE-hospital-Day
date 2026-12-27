import { useEffect, useState } from 'react'
import { TextField } from '@mui/material'
import type { Professional } from '@uce/shared'
import { apiClient } from '../../api/client'
import { EmptyState, ErrorState, LoadingState } from '../ui/RequestStates'
import ProfessionalCardList from './ProfessionalCardList'
import { describeCatalogError } from './catalog-errors'

type ProfessionalsResult =
  | { kind: 'success'; professionals: Professional[] }
  | { kind: 'error'; message: string }

export interface ProfessionalSelectProps {
  /** Id of the chosen unit; the control stays disabled until there is one. */
  careUnitId: string | null
  /** Id of the chosen professional, or null when none is chosen. */
  value: string | null
  onChange: (professional: Professional | null) => void
}

/**
 * Lists the active professionals of the chosen unit. The patient always chooses: nothing is
 * selected automatically, even when the unit has a single professional.
 */
export default function ProfessionalSelect({ careUnitId, value, onChange }: ProfessionalSelectProps) {
  // The result is kept with the unit it belongs to, so a reply for a previous unit is never shown.
  const [loaded, setLoaded] = useState<{ careUnitId: string; result: ProfessionalsResult } | null>(
    null,
  )
  // Changing the attempt number runs the request again (retry after an error).
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    if (!careUnitId) return
    let active = true
    apiClient
      .getProfessionals(careUnitId)
      .then((professionals) => {
        if (active) setLoaded({ careUnitId, result: { kind: 'success', professionals } })
      })
      .catch((error: unknown) => {
        if (active) {
          setLoaded({ careUnitId, result: { kind: 'error', message: describeCatalogError(error) } })
        }
      })
    return () => {
      active = false
    }
  }, [careUnitId, attempt])

  function retry() {
    setLoaded(null)
    setAttempt((current) => current + 1)
  }

  if (!careUnitId) {
    return (
      <TextField
        select
        fullWidth
        disabled
        id="professional-select"
        label="Profesional"
        value=""
        helperText="Elige primero una unidad."
        slotProps={{ select: { native: true }, inputLabel: { shrink: true } }}
      >
        <option value="">Elige un profesional</option>
      </TextField>
    )
  }

  const result = loaded?.careUnitId === careUnitId ? loaded.result : null
  if (!result) {
    return <LoadingState label="Cargando profesionales…" />
  }
  if (result.kind === 'error') {
    return <ErrorState message={`Profesionales: ${result.message}`} onRetry={retry} />
  }
  if (result.professionals.length === 0) {
    return <EmptyState message="Esta unidad no tiene profesionales disponibles." />
  }

  return (
    <ProfessionalCardList professionals={result.professionals} value={value} onChange={onChange} />
  )
}
import { useEffect, useState } from 'react'
import { Alert, CircularProgress, Stack, TextField, Typography } from '@mui/material'
import type { Professional } from '@uce/shared'
import { apiClient } from '../../api/client'
import { describeCatalogError } from './catalog-errors'

type ProfessionalsResult =
  | { kind: 'success'; professionals: Professional[] }
  | { kind: 'error'; message: string }

export interface ProfessionalSelectProps {
  /** Id of the chosen unit; the select stays disabled until there is one. */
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
  }, [careUnitId])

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
    return (
      <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
        <CircularProgress size={20} />
        <Typography>Cargando profesionales…</Typography>
      </Stack>
    )
  }
  if (result.kind === 'error') {
    return <Alert severity="error">Profesionales: {result.message}</Alert>
  }
  if (result.professionals.length === 0) {
    return <Alert severity="info">Esta unidad no tiene profesionales disponibles.</Alert>
  }

  const { professionals } = result
  return (
    <TextField
      select
      fullWidth
      id="professional-select"
      label="Profesional"
      value={value ?? ''}
      onChange={(event) => {
        onChange(professionals.find((professional) => professional.id === event.target.value) ?? null)
      }}
      slotProps={{ select: { native: true }, inputLabel: { shrink: true } }}
    >
      <option value="">Elige un profesional</option>
      {professionals.map((professional) => (
        <option key={professional.id} value={professional.id}>
          {professional.displayName}
        </option>
      ))}
    </TextField>
  )
}

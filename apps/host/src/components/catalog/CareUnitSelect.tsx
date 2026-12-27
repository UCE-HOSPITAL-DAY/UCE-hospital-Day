import { useEffect, useState } from 'react'
import { TextField } from '@mui/material'
import type { CareUnit } from '@uce/shared'
import { apiClient } from '../../api/client'
import { EmptyState, ErrorState, LoadingState } from '../ui/RequestStates'
import { describeCatalogError } from './catalog-errors'

type UnitsState =
  | { kind: 'loading' }
  | { kind: 'success'; units: CareUnit[] }
  | { kind: 'error'; message: string }

export interface CareUnitSelectProps {
  /** Id of the chosen unit, or null when none is chosen. */
  value: string | null
  onChange: (unit: CareUnit | null) => void
}

/** Lists the active healthcare units returned by the API and reports the chosen one. */
export default function CareUnitSelect({ value, onChange }: CareUnitSelectProps) {
  const [state, setState] = useState<UnitsState>({ kind: 'loading' })
  // Changing the attempt number runs the request again (retry after an error).
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    let active = true
    apiClient
      .getCareUnits()
      .then((units) => {
        if (active) setState({ kind: 'success', units })
      })
      .catch((error: unknown) => {
        if (active) setState({ kind: 'error', message: describeCatalogError(error) })
      })
    return () => {
      active = false
    }
  }, [attempt])

  function retry() {
    setState({ kind: 'loading' })
    setAttempt((current) => current + 1)
  }

  if (state.kind === 'loading') {
    return <LoadingState label="Cargando unidades…" />
  }
  if (state.kind === 'error') {
    return <ErrorState message={`Unidades: ${state.message}`} onRetry={retry} />
  }
  if (state.units.length === 0) {
    return <EmptyState message="No hay unidades disponibles." />
  }

  const { units } = state
  return (
    <TextField
      select
      fullWidth
      id="care-unit-select"
      label="Unidad de atención"
      value={value ?? ''}
      onChange={(event) => {
        onChange(units.find((unit) => unit.id === event.target.value) ?? null)
      }}
      slotProps={{ select: { native: true }, inputLabel: { shrink: true } }}
    >
      <option value="">Elige una unidad</option>
      {units.map((unit) => (
        <option key={unit.id} value={unit.id}>
          {unit.name}
        </option>
      ))}
    </TextField>
  )
}
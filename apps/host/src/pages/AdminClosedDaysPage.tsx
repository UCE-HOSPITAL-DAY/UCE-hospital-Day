import { useState } from 'react'
import type { FormEvent } from 'react'
import { Alert, Box, Button, Stack, TextField, Typography } from '@mui/material'
import type { AdminClosedDay } from '@uce/shared'
import { apiClient } from '../api/client'
import ClosedDaysTable from '../components/admin/ClosedDaysTable'
import { describeClosedDaySaveError } from '../components/admin/closed-day-errors'
import { EmptyState, ErrorState, LoadingState } from '../components/ui/RequestStates'
import { clinicTimeZone } from '../config/appointments'
import { useClosedDays } from '../hooks/useClosedDays'
import { todayIn } from '../utils/agenda-day'

/** Same limit as the description column of the backend (catalog.closed_days). */
const descriptionLimit = 500

export default function AdminClosedDaysPage() {
  const [state, retry] = useClosedDays()
  const [date, setDate] = useState('')
  const [description, setDescription] = useState('')
  const [saving, setSaving] = useState(false)
  const [removingId, setRemovingId] = useState<string>()
  const [error, setError] = useState<string>()
  const today = todayIn(clinicTimeZone)

  async function register(event: FormEvent) {
    event.preventDefault()
    setSaving(true)
    setError(undefined)
    try {
      await apiClient.createClosedDay({ date, description: description.trim() || undefined })
      setDate('')
      setDescription('')
      retry()
    } catch (failure) {
      setError(describeClosedDaySaveError(failure))
    } finally {
      setSaving(false)
    }
  }

  async function remove(closedDay: AdminClosedDay) {
    setRemovingId(closedDay.id)
    setError(undefined)
    try {
      await apiClient.removeClosedDay(closedDay.id)
      retry()
    } catch (failure) {
      setError(describeClosedDaySaveError(failure))
    } finally {
      setRemovingId(undefined)
    }
  }

  return (
    <Stack spacing={3} sx={{ maxWidth: 1120 }}>
      <Box>
        <Typography variant="h1">Días cerrados</Typography>
        <Typography color="text.secondary">
          Días de lunes a viernes sin atención. Los sábados y domingos siempre están cerrados.
        </Typography>
      </Box>
      <Stack
        component="form"
        aria-label="Registrar día cerrado"
        onSubmit={(event) => void register(event)}
        direction={{ xs: 'column', sm: 'row' }}
        spacing={2}
        sx={{ alignItems: { sm: 'flex-start' } }}
      >
        <TextField
          label="Fecha"
          type="date"
          value={date}
          onChange={(event) => setDate(event.target.value)}
          required
          slotProps={{ inputLabel: { shrink: true } }}
        />
        <TextField
          label="Descripción (opcional)"
          value={description}
          onChange={(event) => setDescription(event.target.value)}
          error={description.trim().length > descriptionLimit}
          helperText={`${description.trim().length}/${descriptionLimit} caracteres`}
          sx={{ flexGrow: 1 }}
        />
        <Button
          type="submit"
          variant="contained"
          disabled={saving || date === '' || description.trim().length > descriptionLimit}
          sx={{ minHeight: 56 }}
        >
          {saving ? 'Registrando…' : 'Registrar'}
        </Button>
      </Stack>
      <Typography variant="body2" color="text.secondary">
        Se registra desde 12 meses antes hasta 36 horas antes de las 07:30 del día, y solo se puede quitar antes
        de que el día empiece.
      </Typography>
      {error && <Alert severity="error">{error}</Alert>}
      {state.status === 'loading' && <LoadingState label="Cargando días cerrados…" />}
      {state.status === 'error' && <ErrorState message={state.message} onRetry={retry} />}
      {state.status === 'success' && state.closedDays.length === 0 && (
        <EmptyState message="Todavía no hay días cerrados registrados." />
      )}
      {state.status === 'success' && state.closedDays.length > 0 && (
        <ClosedDaysTable
          closedDays={state.closedDays}
          today={today}
          removingId={removingId}
          onRemove={(closedDay) => void remove(closedDay)}
        />
      )}
    </Stack>
  )
}

import { useId, useState } from 'react'
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControlLabel,
  Stack,
  Switch,
  TextField,
  Typography,
} from '@mui/material'
import type { ScheduleBlock, ScheduleDay, UpdateScheduleBlockRequest } from '@uce/shared'
import { apiClient } from '../../api/client'
import { scheduleDayLabels, scheduleDays, scheduleHours } from '../../config/schedules'
import { describeScheduleSaveError } from './schedule-errors'

interface ScheduleDialogProps {
  professionalId: string
  /** The block to edit, or null to add a new one. */
  block: ScheduleBlock | null
  onClose: () => void
  onSaved: () => void
}

interface FormValues {
  day: ScheduleDay
  start: string
  end: string
  active: boolean
}

/** Only the fields that differ from the stored block, so the backend keeps everything else as it is. */
function changesOf(block: ScheduleBlock, form: FormValues): UpdateScheduleBlockRequest {
  const changes: UpdateScheduleBlockRequest = {}
  if (form.day !== block.day) changes.day = form.day
  if (form.start !== block.start) changes.start = form.start
  if (form.end !== block.end) changes.end = form.end
  if (form.active !== block.active) changes.active = form.active
  return changes
}

const timeInput = { min: scheduleHours.opening, max: scheduleHours.closing, step: scheduleHours.stepSeconds }

export default function ScheduleDialog({ professionalId, block, onClose, onSaved }: ScheduleDialogProps) {
  const titleId = useId()
  const [day, setDay] = useState<ScheduleDay>(block?.day ?? 'MONDAY')
  const [start, setStart] = useState(block?.start ?? '')
  const [end, setEnd] = useState(block?.end ?? '')
  const [active, setActive] = useState(block?.active ?? true)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const timesMissing = start === '' || end === ''
  // "HH:mm" texts compare in time order.
  const endNotAfterStart = !timesMissing && end <= start
  const changes = block ? changesOf(block, { day, start, end, active }) : null
  const hasChanges = changes === null || Object.keys(changes).length > 0
  const canSave = !submitting && !timesMissing && !endNotAfterStart && hasChanges

  function close() {
    if (!submitting) onClose()
  }

  async function save() {
    if (!canSave) return
    setSubmitting(true)
    setError(null)
    try {
      if (block) {
        await apiClient.updateSchedule(block.id, changes ?? {})
      } else {
        await apiClient.createSchedule(professionalId, { day, start, end })
      }
      onClose()
      onSaved()
    } catch (failure) {
      setError(describeScheduleSaveError(failure))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <Dialog open onClose={close} fullWidth maxWidth="sm" aria-labelledby={titleId}>
      <DialogTitle id={titleId}>{block ? 'Editar bloque' : 'Agregar bloque'}</DialogTitle>
      <DialogContent>
        <Stack spacing={2.5} sx={{ pt: 1 }}>
          <TextField
            select
            label="Día"
            value={day}
            onChange={(event) => setDay(event.target.value as ScheduleDay)}
            slotProps={{ select: { native: true }, inputLabel: { shrink: true } }}
          >
            {scheduleDays.map((value) => (
              <option key={value} value={value}>
                {scheduleDayLabels[value]}
              </option>
            ))}
          </TextField>
          <TextField
            type="time"
            label="Inicio"
            value={start}
            onChange={(event) => setStart(event.target.value)}
            required
            slotProps={{ htmlInput: timeInput, inputLabel: { shrink: true } }}
          />
          <TextField
            type="time"
            label="Fin"
            value={end}
            onChange={(event) => setEnd(event.target.value)}
            required
            error={endNotAfterStart}
            helperText={
              endNotAfterStart
                ? 'La hora de fin debe ser posterior al inicio.'
                : `Horario institucional: lunes a viernes, de ${scheduleHours.opening} a ${scheduleHours.closing}.`
            }
            slotProps={{ htmlInput: timeInput, inputLabel: { shrink: true } }}
          />
          {block && (
            <Stack>
              <FormControlLabel
                control={<Switch checked={active} onChange={(event) => setActive(event.target.checked)} />}
                label="Bloque activo"
              />
              <Typography variant="body2" color="text.secondary">
                Un bloque inactivo deja de ofrecer horarios para reservar. Desactivarlo no borra nada.
              </Typography>
            </Stack>
          )}
          {error && <Alert severity="error">{error}</Alert>}
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={close} disabled={submitting} sx={{ minHeight: 44 }}>
          Cancelar
        </Button>
        <Button variant="contained" onClick={save} disabled={!canSave} sx={{ minHeight: 44 }}>
          {submitting ? 'Guardando…' : block ? 'Guardar cambios' : 'Agregar'}
        </Button>
      </DialogActions>
    </Dialog>
  )
}

import { useId, useState } from 'react'
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogContentText,
  DialogTitle,
} from '@mui/material'
import type { AppointmentSummary, AttendanceOutcome } from '@uce/shared'
import { apiClient } from '../../api/client'
import { clinicTimeZone } from '../../config/appointments'
import { formatSlotTime } from '../../utils/slot-format'
import { describeAttendanceError } from './agenda-errors'

const copy = {
  ATTENDED: {
    button: 'Marcar atendida',
    title: '¿Marcar la cita como atendida?',
    confirm: 'Sí, marcar atendida',
    color: 'primary',
  },
  NO_SHOW: {
    button: 'Marcar ausente',
    title: '¿Marcar la cita como ausente?',
    confirm: 'Sí, marcar ausente',
    color: 'warning',
  },
} as const satisfies Record<AttendanceOutcome, { button: string; title: string; confirm: string; color: string }>

interface AttendanceActionProps {
  appointment: AppointmentSummary
  outcome: AttendanceOutcome
  /** Receives the appointment as the backend stored it. */
  onRecorded: (appointment: AppointmentSummary) => void
}

/** Records one attendance result after a confirmation, because the result cannot be changed later. */
export default function AttendanceAction({ appointment, outcome, onRecorded }: AttendanceActionProps) {
  const titleId = useId()
  const descriptionId = useId()
  const [open, setOpen] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string>()
  const text = copy[outcome]

  function close() {
    if (submitting) return
    setOpen(false)
    setError(undefined)
  }

  async function confirm() {
    setSubmitting(true)
    setError(undefined)
    try {
      const recorded = await apiClient.recordAttendance(appointment.appointmentId, outcome)
      setOpen(false)
      onRecorded(recorded)
    } catch (failure) {
      setError(describeAttendanceError(failure, outcome))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <>
      <Button variant="outlined" color={text.color} onClick={() => setOpen(true)} sx={{ minHeight: 44 }}>
        {text.button}
      </Button>
      <Dialog open={open} onClose={close} aria-labelledby={titleId} aria-describedby={descriptionId}>
        <DialogTitle id={titleId}>{text.title}</DialogTitle>
        <DialogContent>
          <DialogContentText id={descriptionId}>
            Cita de {formatSlotTime(appointment.start, clinicTimeZone)} –{' '}
            {formatSlotTime(appointment.end, clinicTimeZone)}. Una vez registrado, el resultado no se puede
            cambiar.
          </DialogContentText>
          {error && (
            <Alert severity="error" sx={{ mt: 2 }}>
              {error}
            </Alert>
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={close} disabled={submitting} sx={{ minHeight: 44 }}>
            Volver
          </Button>
          <Button
            onClick={() => void confirm()}
            color={text.color}
            variant="contained"
            disabled={submitting}
            sx={{ minHeight: 44 }}
          >
            {submitting ? 'Registrando…' : text.confirm}
          </Button>
        </DialogActions>
      </Dialog>
    </>
  )
}

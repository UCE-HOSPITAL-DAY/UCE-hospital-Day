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
import type { AppointmentSummary } from '@uce/shared'
import { apiClient } from '../../api/client'
import { clinicTimeZone } from '../../config/appointments'
import { formatSlotDate, formatSlotTime } from '../../utils/slot-format'
import { describeCancellationError } from './appointment-errors'

interface CancelAppointmentActionProps {
  appointment: AppointmentSummary
  onCancelled: () => void
  disabled?: boolean
  /** Id of the visible text that explains when the appointment can be changed. */
  describedBy?: string
}

export default function CancelAppointmentAction({
  appointment,
  onCancelled,
  disabled,
  describedBy,
}: CancelAppointmentActionProps) {
  const titleId = useId()
  const descriptionId = useId()
  const [open, setOpen] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string>()

  function close() {
    if (submitting) return
    setOpen(false)
    setError(undefined)
  }

  async function confirm() {
    setSubmitting(true)
    setError(undefined)
    try {
      await apiClient.cancelAppointment(appointment.appointmentId)
      setOpen(false)
      onCancelled()
    } catch (failure) {
      setError(describeCancellationError(failure))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <>
      <Button
        variant="outlined"
        color="error"
        onClick={() => setOpen(true)}
        disabled={disabled}
        aria-describedby={describedBy}
        sx={{ minHeight: 44 }}
      >
        Cancelar cita
      </Button>
      <Dialog open={open} onClose={close} aria-labelledby={titleId} aria-describedby={descriptionId}>
        <DialogTitle id={titleId}>¿Cancelar esta cita?</DialogTitle>
        <DialogContent>
          <DialogContentText id={descriptionId}>
            Vas a cancelar la cita del {formatSlotDate(appointment.start, clinicTimeZone)}, de{' '}
            {formatSlotTime(appointment.start, clinicTimeZone)} –{' '}
            {formatSlotTime(appointment.end, clinicTimeZone)}. El horario quedará libre y no podrás deshacer
            la cancelación. Solo se puede cancelar hasta 30 minutos antes del inicio.
          </DialogContentText>
          {error && (
            <Alert severity="error" sx={{ mt: 2 }}>
              {error}
            </Alert>
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={close} disabled={submitting} sx={{ minHeight: 44 }}>
            Mantener cita
          </Button>
          <Button
            onClick={() => void confirm()}
            color="error"
            variant="contained"
            disabled={submitting}
            sx={{ minHeight: 44 }}
          >
            {submitting ? 'Cancelando…' : 'Sí, cancelar cita'}
          </Button>
        </DialogActions>
      </Dialog>
    </>
  )
}

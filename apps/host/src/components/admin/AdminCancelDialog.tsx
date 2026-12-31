import { useId, useState } from 'react'
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogContentText,
  DialogTitle,
  TextField,
} from '@mui/material'
import type { AdminAppointment } from '@uce/shared'
import { apiClient } from '../../api/client'
import { adminCancellationReasonLimit, clinicTimeZone } from '../../config/appointments'
import { formatSlotDate, formatSlotTime } from '../../utils/slot-format'
import { describeAdminCancellationError } from './admin-appointment-errors'

interface AdminCancelDialogProps {
  item: AdminAppointment
  onClose: () => void
  onCancelled: () => void
}

/** Cancels an active appointment for the hospital; the reason is required and is kept in the history. */
export default function AdminCancelDialog({ item, onClose, onCancelled }: AdminCancelDialogProps) {
  const titleId = useId()
  const [reason, setReason] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string>()
  const { appointment } = item
  const trimmed = reason.trim()
  const invalid = trimmed.length === 0 || trimmed.length > adminCancellationReasonLimit

  function close() {
    if (!submitting) onClose()
  }

  async function confirm() {
    setSubmitting(true)
    setError(undefined)
    try {
      await apiClient.cancelAppointmentAsAdmin(appointment.appointmentId, trimmed)
      onCancelled()
      onClose()
    } catch (failure) {
      setError(describeAdminCancellationError(failure))
      setSubmitting(false)
    }
  }

  return (
    <Dialog open onClose={close} aria-labelledby={titleId} fullWidth maxWidth="sm">
      <DialogTitle id={titleId}>Cancelar cita</DialogTitle>
      <DialogContent>
        <DialogContentText sx={{ mb: 2 }}>
          Cita de {item.patientName ?? 'paciente sin perfil'} del {formatSlotDate(appointment.start, clinicTimeZone)},
          de {formatSlotTime(appointment.start, clinicTimeZone)} – {formatSlotTime(appointment.end, clinicTimeZone)}.
          El horario quedará libre y no se puede deshacer.
        </DialogContentText>
        <TextField
          label="Motivo de la cancelación"
          value={reason}
          onChange={(event) => setReason(event.target.value)}
          required
          multiline
          minRows={2}
          fullWidth
          error={trimmed.length > adminCancellationReasonLimit}
          helperText={`${trimmed.length}/${adminCancellationReasonLimit} caracteres`}
        />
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
          color="error"
          variant="contained"
          disabled={submitting || invalid}
          sx={{ minHeight: 44 }}
        >
          {submitting ? 'Cancelando…' : 'Cancelar cita'}
        </Button>
      </DialogActions>
    </Dialog>
  )
}

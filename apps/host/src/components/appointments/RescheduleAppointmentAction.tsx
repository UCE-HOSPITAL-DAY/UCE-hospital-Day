import { useId, useState } from 'react'
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogContentText,
  DialogTitle,
  Stack,
  Typography,
} from '@mui/material'
import type { AppointmentSummary, AvailabilitySlot } from '@uce/shared'
import { apiClient } from '../../api/client'
import { clinicTimeZone } from '../../config/appointments'
import { useProfessionalAvailability } from '../../hooks/useProfessionalAvailability'
import { formatSlotDate, formatSlotTime } from '../../utils/slot-format'
import AvailabilitySlotSelect from '../AvailabilitySlotSelect'
import { isStaleSlotError } from '../booking/booking-errors'
import { describeReschedulingError } from './appointment-errors'

interface RescheduleAppointmentActionProps {
  appointment: AppointmentSummary
  onRescheduled: () => void
  disabled?: boolean
  /** Id of the visible text that explains when the appointment can be changed. */
  describedBy?: string
}

interface RescheduleDialogProps {
  appointment: AppointmentSummary
  onRescheduled: () => void
  onClose: () => void
}

export default function RescheduleAppointmentAction({
  appointment,
  onRescheduled,
  disabled,
  describedBy,
}: RescheduleAppointmentActionProps) {
  const [open, setOpen] = useState(false)

  return (
    <>
      <Button
        variant="outlined"
        onClick={() => setOpen(true)}
        disabled={disabled}
        aria-describedby={describedBy}
        sx={{ minHeight: 44 }}
      >
        Reprogramar cita
      </Button>
      {open && (
        <RescheduleDialog
          appointment={appointment}
          onRescheduled={onRescheduled}
          onClose={() => setOpen(false)}
        />
      )}
    </>
  )
}

function RescheduleDialog({ appointment, onRescheduled, onClose }: RescheduleDialogProps) {
  const titleId = useId()
  const descriptionId = useId()
  const [availability, retryAvailability] = useProfessionalAvailability(appointment.professionalId)
  const [slot, setSlot] = useState<AvailabilitySlot | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string>()

  function close() {
    if (!submitting) onClose()
  }

  async function confirm() {
    if (!slot) return
    setSubmitting(true)
    setError(undefined)
    try {
      await apiClient.rescheduleAppointment(appointment.appointmentId, slot.start)
      onClose()
      onRescheduled()
    } catch (failure) {
      setError(describeReschedulingError(failure))
      if (isStaleSlotError(failure)) {
        setSlot(null)
        retryAvailability()
      }
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <Dialog open onClose={close} fullWidth maxWidth="sm" aria-labelledby={titleId} aria-describedby={descriptionId}>
      <DialogTitle id={titleId}>Reprogramar cita</DialogTitle>
      <DialogContent>
        <Stack spacing={2}>
          <DialogContentText id={descriptionId}>
            Cita actual: {formatSlotDate(appointment.start, clinicTimeZone)}, de{' '}
            {formatSlotTime(appointment.start, clinicTimeZone)} –{' '}
            {formatSlotTime(appointment.end, clinicTimeZone)}. Elige otro horario con el mismo profesional. Solo
            se puede reprogramar hasta 30 minutos antes del inicio.
          </DialogContentText>
          <AvailabilitySlotSelect
            state={availability}
            value={slot}
            onChange={setSlot}
            onRetry={retryAvailability}
          />
          {slot && (
            <Typography sx={{ fontWeight: 600 }}>
              Nuevo horario: {formatSlotDate(slot.start, clinicTimeZone)}, de{' '}
              {formatSlotTime(slot.start, clinicTimeZone)} – {formatSlotTime(slot.end, clinicTimeZone)}.
            </Typography>
          )}
          {error && <Alert severity="error">{error}</Alert>}
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={close} disabled={submitting} sx={{ minHeight: 44 }}>
          Mantener horario actual
        </Button>
        <Button
          onClick={() => void confirm()}
          variant="contained"
          disabled={!slot || submitting}
          sx={{ minHeight: 44 }}
        >
          {submitting ? 'Reprogramando…' : 'Confirmar nuevo horario'}
        </Button>
      </DialogActions>
    </Dialog>
  )
}

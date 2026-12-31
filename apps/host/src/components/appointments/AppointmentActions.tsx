import { useId } from 'react'
import { Stack, Typography } from '@mui/material'
import type { AppointmentSummary } from '@uce/shared'
import { changeDeadlineMinutes } from '../../config/appointments'
import { canTryToCancel, canTryToReschedule, isChangeDeadlinePassed } from '../../utils/appointment-summary'
import CancelAppointmentAction from './CancelAppointmentAction'
import RescheduleAppointmentAction from './RescheduleAppointmentAction'

interface AppointmentActionsProps {
  appointment: AppointmentSummary
  now: Date
  onCancelled: () => void
  onRescheduled: () => void
}

/**
 * Buttons to change an appointment that has not started, with a text about the deadline (BR-06, BR-23).
 * After the deadline they stay visible but disabled, so the patient learns why.
 */
export default function AppointmentActions({
  appointment,
  now,
  onCancelled,
  onRescheduled,
}: AppointmentActionsProps) {
  const deadlineId = useId()
  // Every appointment that can be rescheduled can also be cancelled.
  if (!canTryToCancel(appointment, now)) return null
  const deadlinePassed = isChangeDeadlinePassed(appointment, now)
  // A PENDING appointment can only be cancelled, so its text does not mention rescheduling.
  const canReschedule = canTryToReschedule(appointment, now)
  const lateActions = canReschedule ? 'cancelar ni reprogramar' : 'cancelar'
  const allowedActions = canReschedule ? 'cancelar o reprogramar' : 'cancelar'

  return (
    <>
      <Stack direction="row" useFlexGap spacing={1} sx={{ flexWrap: 'wrap' }}>
        {canReschedule && (
          <RescheduleAppointmentAction
            appointment={appointment}
            onRescheduled={onRescheduled}
            disabled={deadlinePassed}
            describedBy={deadlineId}
          />
        )}
        <CancelAppointmentAction
          appointment={appointment}
          onCancelled={onCancelled}
          disabled={deadlinePassed}
          describedBy={deadlineId}
        />
      </Stack>
      <Typography id={deadlineId} variant="body2" color="textSecondary">
        {deadlinePassed
          ? `Ya no puedes ${lateActions}: faltan menos de ${changeDeadlineMinutes} minutos para el inicio.`
          : `Puedes ${allowedActions} hasta ${changeDeadlineMinutes} minutos antes.`}
      </Typography>
    </>
  )
}

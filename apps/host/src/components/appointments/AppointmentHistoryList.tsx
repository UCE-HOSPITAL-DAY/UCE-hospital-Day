import { Paper, Stack, Typography } from '@mui/material'
import type { AppointmentSummary } from '@uce/shared'
import { billingModeLabels, cancellationReasonLabels } from '../../config/appointments'
import { useNow } from '../../hooks/useNow'
import { formatSlotDate, formatSlotTime } from '../../utils/slot-format'
import StatusBadge from '../ui/StatusBadge'
import AppointmentActions from './AppointmentActions'

interface AppointmentHistoryListProps {
  appointments: AppointmentSummary[]
  timeZone: string
  onCancelled: () => void
  onRescheduled: () => void
}

export default function AppointmentHistoryList({ appointments, timeZone, onCancelled, onRescheduled }: AppointmentHistoryListProps) {
  const now = useNow()

  return (
    <Stack component="ul" spacing={2} sx={{ listStyle: 'none', m: 0, p: 0 }}>
      {appointments.map((appointment) => {
        const reason = appointment.cancellationReason
          ? cancellationReasonLabels[appointment.cancellationReason]
          : undefined
        return (
          <Paper
            key={appointment.appointmentId}
            component="li"
            variant="outlined"
            sx={{
              p: 2.5,
              display: 'flex',
              flexWrap: 'wrap',
              gap: 2,
              alignItems: 'center',
              justifyContent: 'space-between',
            }}
          >
            <Stack spacing={0.5}>
              <Typography sx={{ fontWeight: 600 }}>{formatSlotDate(appointment.start, timeZone)}</Typography>
              <Typography color="text.secondary">
                {formatSlotTime(appointment.start, timeZone)} – {formatSlotTime(appointment.end, timeZone)}
              </Typography>
              <Typography variant="body2" color="text.secondary">
                {billingModeLabels[appointment.billingMode]}
              </Typography>
              {reason && <Typography variant="body2">{reason}</Typography>}
            </Stack>
            <Stack spacing={1} sx={{ alignItems: { xs: 'flex-start', sm: 'flex-end' } }}>
              <StatusBadge status={appointment.status} />
              <AppointmentActions
                appointment={appointment}
                now={now}
                onCancelled={onCancelled}
                onRescheduled={onRescheduled}
              />
            </Stack>
          </Paper>
        )
      })}
    </Stack>
  )
}

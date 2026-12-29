import { Button, Paper, Stack, Typography } from '@mui/material'
import type { AppointmentSummary } from '@uce/shared'
import { Link } from 'react-router-dom'
import { clinicTimeZone } from '../../config/appointments'
import type { AppointmentNames } from '../../hooks/useAppointmentNames'
import { formatSlotDate, formatSlotTime } from '../../utils/slot-format'
import StatusBadge from '../ui/StatusBadge'

interface NextAppointmentCardProps {
  appointment: AppointmentSummary
  names: AppointmentNames
}

export default function NextAppointmentCard({ appointment, names }: NextAppointmentCardProps) {
  return (
    <Paper component="section" variant="outlined" aria-label="Próxima cita" sx={{ p: 3 }}>
      <Stack spacing={1.5}>
        <Stack direction="row" spacing={2} sx={{ alignItems: 'center', justifyContent: 'space-between' }}>
          <Typography variant="h2">Próxima cita</Typography>
          <StatusBadge status={appointment.status} />
        </Stack>
        <Typography sx={{ fontWeight: 600 }}>{formatSlotDate(appointment.start, clinicTimeZone)}</Typography>
        <Typography color="text.secondary">
          {formatSlotTime(appointment.start, clinicTimeZone)} – {formatSlotTime(appointment.end, clinicTimeZone)}
        </Typography>
        {names.serviceName && <Typography>{names.serviceName}</Typography>}
        {names.professionalName && <Typography>{names.professionalName}</Typography>}
        <Button component={Link} to="/appointments" variant="outlined" sx={{ alignSelf: 'flex-start' }}>
          Gestionar citas
        </Button>
      </Stack>
    </Paper>
  )
}
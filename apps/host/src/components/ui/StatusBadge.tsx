import { Chip } from '@mui/material'
import type { AppointmentStatus } from '@uce/shared'
import { appointmentStatusColors, appointmentStatusPresentation } from '../../config/appointmentStatus'

interface StatusBadgeProps {
  status: AppointmentStatus
}

export default function StatusBadge({ status }: StatusBadgeProps) {
  const { label, icon: Icon } = appointmentStatusPresentation[status]
  const { background, text } = appointmentStatusColors[status]

  return (
    <Chip
      size="small"
      label={label}
      icon={<Icon />}
      sx={{ bgcolor: background, color: text, fontWeight: 600, '& .MuiChip-icon': { color: 'inherit' } }}
    />
  )
}

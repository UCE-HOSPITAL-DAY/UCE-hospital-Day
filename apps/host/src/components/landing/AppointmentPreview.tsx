import { Box, Typography } from '@mui/material'
import StatusBadge from '../ui/StatusBadge'

export default function AppointmentPreview() {
  return (
    <Box
      aria-hidden
      sx={{ bgcolor: 'background.paper', color: 'text.primary', borderRadius: 2, p: 3, maxWidth: 360, width: '100%' }}
    >
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 2 }}>
        <Typography variant="h3" component="p" color="primary">
          Tu próxima cita
        </Typography>
        <StatusBadge status="CONFIRMED" />
      </Box>
      <Typography sx={{ fontWeight: 600 }}>Medicina General</Typography>
      <Typography variant="body2" color="text.secondary">
        Dra. Lucía Paredes · 09:15 – 09:30
      </Typography>
    </Box>
  )
}

import { Box, Stack, Typography } from '@mui/material'
import AppointmentsTable from '../components/admin/AppointmentsTable'
import IndicatorCard from '../components/admin/IndicatorCard'
import { adminAppointments, adminIndicators, demoDataCaption } from '../config/adminDemo'

const appointmentsTitle = 'Citas registradas'

export default function AdminPage() {
  return (
    <Stack spacing={3} sx={{ maxWidth: 1120 }}>
      <Box>
        <Typography variant="h1">Panel administrativo</Typography>
        <Typography color="text.secondary">Resumen de operaciones</Typography>
      </Box>
      <Box
        sx={{
          display: 'grid',
          gap: 2,
          gridTemplateColumns: { xs: 'minmax(0, 1fr)', sm: 'repeat(3, minmax(0, 1fr))' },
        }}
      >
        {adminIndicators.map(({ label, value }) => (
          <IndicatorCard key={label} label={label} value={value} caption={demoDataCaption} />
        ))}
      </Box>
      <Stack spacing={1.5} component="section">
        <Typography variant="h2">{appointmentsTitle}</Typography>
        <AppointmentsTable label={appointmentsTitle} rows={adminAppointments} />
      </Stack>
    </Stack>
  )
}

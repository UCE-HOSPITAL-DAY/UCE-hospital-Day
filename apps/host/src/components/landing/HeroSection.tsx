import { Box, Container, Typography } from '@mui/material'
import AppointmentPreview from './AppointmentPreview'
import BookingButton from './BookingButton'

export default function HeroSection() {
  return (
    <Container component="section" maxWidth="lg" sx={{ pt: 3.5 }}>
      <Box
        sx={{
          bgcolor: 'primary.main',
          color: 'common.white',
          borderRadius: 2.4,
          p: { xs: 3, md: 6 },
          pb: { xs: 6, md: 10 },
          display: 'grid',
          gap: 4,
          alignItems: 'center',
          gridTemplateColumns: { xs: '1fr', md: '1.2fr 1fr' },
        }}
      >
        <Box sx={{ display: 'flex', flexDirection: 'column', gap: 2.5 }}>
          <Typography variant="overline" color="secondary.light" sx={{ fontWeight: 700, letterSpacing: '0.08em' }}>
            Atención médica para la comunidad universitaria
          </Typography>
          <Typography variant="h1" component="h1" sx={{ fontSize: { xs: 32, md: 46 }, fontWeight: 700 }}>
            Tu cita médica, en menos de 2 minutos.
          </Typography>
          <Typography sx={{ maxWidth: 480, opacity: 0.9 }}>
            Reserva en línea con los profesionales del Hospital del Día UCE. Elige servicio, profesional y horario.
          </Typography>
          <Box>
            <BookingButton variant="contained" color="secondary" size="large">
              Agenda tu cita
            </BookingButton>
          </Box>
        </Box>
        <Box sx={{ display: 'flex', justifyContent: { xs: 'flex-start', md: 'center' } }}>
          <AppointmentPreview />
        </Box>
      </Box>
    </Container>
  )
}

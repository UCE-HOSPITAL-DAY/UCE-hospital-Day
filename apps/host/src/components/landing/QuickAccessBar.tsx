import { Box, Container, Paper, Typography } from '@mui/material'
import { typography } from '@uce/shared'
import { schedule } from '../../config/landing'
import { ArrowForwardIcon, ClockIcon, ShieldIcon } from '../shell/icons'
import BookingButton from './BookingButton'
import CircleBadge from '../ui/CircleBadge'

interface InfoCardProps {
  id?: string
  icon: typeof ClockIcon
  title: string
  text: string
}

function InfoCard({ id, icon: Icon, title, text }: InfoCardProps) {
  return (
    <Paper id={id} variant="outlined" sx={{ p: 2.5, display: 'flex', alignItems: 'center', gap: 2 }}>
      <CircleBadge size={44}>
        <Icon />
      </CircleBadge>
      <Box>
        <Typography variant="h3" component="h2" color="primary">
          {title}
        </Typography>
        <Typography variant="body2" color="text.secondary">
          {text}
        </Typography>
      </Box>
    </Paper>
  )
}

export default function QuickAccessBar() {
  return (
    <Container component="section" aria-label="Accesos rápidos" maxWidth="lg" sx={{ mt: { xs: 2, md: -6 }, position: 'relative', px: { md: 6 } }}>
      <Box sx={{ display: 'grid', gap: 2, gridTemplateColumns: { xs: '1fr', md: 'repeat(3, 1fr)' } }}>
        <BookingButton
          variant="contained"
          color="info"
          sx={{ justifyContent: 'space-between', textAlign: 'left', p: 2.5, minHeight: 104, borderRadius: 1.4 }}
          endIcon={<ArrowForwardIcon fontSize="large" />}
        >
          <Box>
            <Typography component="span" sx={{ display: 'block', fontSize: typography.fontSize.cardTitle, fontWeight: 700 }}>
              Agenda citas médicas
            </Typography>
            <Typography component="span" variant="body2" sx={{ display: 'block', fontWeight: 400 }}>
              Con tu cuenta UCE, en pocos pasos.
            </Typography>
          </Box>
        </BookingButton>
        <InfoCard
          id="horarios"
          icon={ClockIcon}
          title="Horarios de atención"
          text={`${schedule.days}, ${schedule.hours}. ${schedule.timezone}.`}
        />
        <InfoCard icon={ShieldIcon} title="Sin costo para estudiantes" text="Verificamos tu condición de estudiante activo al reservar." />
      </Box>
    </Container>
  )
}

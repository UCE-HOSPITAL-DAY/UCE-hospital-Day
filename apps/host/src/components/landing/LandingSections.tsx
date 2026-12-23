import { Box, Container } from '@mui/material'
import { bookingSteps, careUnits } from '../../config/landing'
import CircleBadge from '../ui/CircleBadge'
import FeatureCard from './FeatureCard'
import SectionHeading from './SectionHeading'

const cardGrid = { display: 'grid', gap: 2, gridTemplateColumns: { xs: '1fr', md: 'repeat(3, 1fr)' } }

export function CareUnitsSection() {
  return (
    <Container component="section" id="servicios" aria-labelledby="titulo-servicios" maxWidth="lg" sx={{ mt: 8 }}>
      <SectionHeading id="titulo-servicios">Unidades de atención</SectionHeading>
      <Box sx={cardGrid}>
        {careUnits.map(({ title, text, icon: Icon }) => (
          <FeatureCard
            key={title}
            title={title}
            text={text}
            leading={
              <CircleBadge>
                <Icon />
              </CircleBadge>
            }
          />
        ))}
      </Box>
    </Container>
  )
}

export function BookingStepsSection() {
  return (
    <Container component="section" id="como-funciona" aria-labelledby="titulo-pasos" maxWidth="lg" sx={{ mt: 8 }}>
      <SectionHeading id="titulo-pasos">Reservar es simple y rápido</SectionHeading>
      <Box sx={cardGrid}>
        {bookingSteps.map(({ title, text }, index) => (
          <FeatureCard
            key={title}
            title={title}
            text={text}
            leading={
              <CircleBadge size={44} filled>
                {index + 1}
              </CircleBadge>
            }
          />
        ))}
      </Box>
    </Container>
  )
}

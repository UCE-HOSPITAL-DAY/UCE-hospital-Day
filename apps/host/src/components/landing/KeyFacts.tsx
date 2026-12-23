import { Box, Container, Typography } from '@mui/material'
import { keyFacts } from '../../config/landing'

export default function KeyFacts() {
  return (
    <Box component="section" aria-label="Datos clave" sx={{ bgcolor: 'primary.main', color: 'common.white', mt: 8, py: 5 }}>
      <Container maxWidth="lg" sx={{ display: 'grid', gap: 3, gridTemplateColumns: { xs: '1fr', md: 'repeat(3, 1fr)' } }}>
        {keyFacts.map(({ value, label }) => (
          <Box key={value} sx={{ textAlign: 'center' }}>
            <Typography component="p" sx={{ fontSize: 40, fontWeight: 700, lineHeight: 1.1 }}>
              {value}
            </Typography>
            <Typography sx={{ mt: 0.75, opacity: 0.85 }}>{label}</Typography>
          </Box>
        ))}
      </Container>
    </Box>
  )
}

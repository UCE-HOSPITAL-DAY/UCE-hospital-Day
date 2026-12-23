import { Box, Container, Typography } from '@mui/material'
import { contactLines, schedule } from '../../config/landing'

function FooterColumn({ title, lines }: { title: string; lines: string[] }) {
  return (
    <Box sx={{ display: 'flex', flexDirection: 'column', gap: 1 }}>
      <Typography component="h2" sx={{ fontWeight: 700 }}>
        {title}
      </Typography>
      {lines.map((line) => (
        <Typography key={line} variant="body2" sx={{ opacity: 0.85 }}>
          {line}
        </Typography>
      ))}
    </Box>
  )
}

export default function LandingFooter() {
  return (
    <Box component="footer" id="contacto" sx={{ bgcolor: 'primary.dark', color: 'common.white', mt: 8 }}>
      <Container maxWidth="lg" sx={{ py: 5, display: 'grid', gap: 4, gridTemplateColumns: { xs: '1fr', md: 'repeat(3, 1fr)' } }}>
        <FooterColumn title="Hospital del Día" lines={['Universidad Central del Ecuador']} />
        <FooterColumn title="Contacto" lines={contactLines} />
        <FooterColumn title="Atención" lines={[`${schedule.days}, ${schedule.hours}`, schedule.timezone]} />
      </Container>
      <Box sx={{ borderTop: 1, borderColor: 'rgba(255,255,255,0.16)', py: 2, textAlign: 'center' }}>
        <Typography variant="caption" sx={{ opacity: 0.8 }}>
          © Hospital del Día UCE · Universidad Central del Ecuador
        </Typography>
      </Box>
    </Box>
  )
}

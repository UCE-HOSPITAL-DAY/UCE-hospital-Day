import { Box, Typography } from '@mui/material'
import { Link as RouterLink } from 'react-router-dom'
import { CrossIcon } from './icons'

export default function BrandMark() {
  return (
    <Box
      component={RouterLink}
      to="/"
      aria-label="Hospital del Día UCE, ir al inicio"
      sx={{ display: 'flex', alignItems: 'center', gap: 1.5, color: 'inherit', textDecoration: 'none' }}
    >
      <Box
        aria-hidden
        sx={{
          width: 40,
          height: 40,
          borderRadius: 1.25,
          bgcolor: 'secondary.main',
          color: 'primary.dark',
          display: 'grid',
          placeItems: 'center',
        }}
      >
        <CrossIcon />
      </Box>
      <Box sx={{ lineHeight: 1.15 }}>
        <Typography component="span" variant="subtitle1" sx={{ display: 'block', fontWeight: 700 }}>
          Hospital del Día
        </Typography>
        <Typography component="span" variant="caption" sx={{ display: 'block', opacity: 0.8 }}>
          Universidad Central del Ecuador
        </Typography>
      </Box>
    </Box>
  )
}

import { Box, Button } from '@mui/material'
import { Link as RouterLink } from 'react-router-dom'

const links = [
  { to: '/', label: 'Inicio' },
  { to: '/patient', label: 'Paciente' },
  { to: '/professional', label: 'Profesional' },
  { to: '/admin', label: 'Administración' },
]

export default function AppNav() {
  return (
    <Box component="nav" sx={{ display: 'flex', flexWrap: 'wrap', gap: 1 }}>
      {links.map((link) => (
        <Button key={link.to} color="inherit" component={RouterLink} to={link.to}>
          {link.label}
        </Button>
      ))}
    </Box>
  )
}
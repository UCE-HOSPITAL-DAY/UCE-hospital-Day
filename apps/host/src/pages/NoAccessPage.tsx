import { Box, Button, Stack, Typography } from '@mui/material'
import { Link as RouterLink } from 'react-router-dom'
import { homePathFor } from '../config/navigation'
import { useRoles } from '../hooks/useRoles'

export interface NoAccessPageProps {
  /** other-role: the page belongs to another role; no-role: the user has no known role at all. */
  reason: 'other-role' | 'no-role'
}

/** Shown instead of a page that the signed-in user may not open (DP-328). */
export default function NoAccessPage({ reason }: NoAccessPageProps) {
  const { roles } = useRoles()
  const noRole = reason === 'no-role'

  return (
    <Stack spacing={2} sx={{ maxWidth: 640 }}>
      <Typography variant="h1">{noRole ? 'Tu cuenta aún no tiene un rol' : 'Sin acceso'}</Typography>
      <Typography>
        {noRole
          ? 'Tu cuenta todavía no tiene un rol asignado, por eso no puede abrir esta página. Comunícate con el Hospital del Día para que te asignen uno.'
          : 'Esta página es para otro tipo de usuario y tu cuenta no tiene permiso para verla.'}
      </Typography>
      <Box>
        <Button variant="contained" component={RouterLink} to={homePathFor(roles)}>
          Ir a mi inicio
        </Button>
      </Box>
    </Stack>
  )
}

import { Box, Button, Typography } from '@mui/material'
import { roleLabels } from '../config/roles'
import { useSession } from '../hooks/useSession'

/** Shows who is signed in, with their role, and the sign-in or sign-out action. */
export default function AuthActions() {
  const { status, user, signIn, signOut } = useSession()

  if (status === 'loading') return null

  if (status === 'authenticated') {
    return (
      <Box sx={{ display: 'flex', alignItems: 'center', gap: 2 }}>
        {user && (
          <Box sx={{ textAlign: 'right' }}>
            <Typography variant="body2" sx={{ fontWeight: 700 }}>
              {user.fullName || user.email}
            </Typography>
            {user.roles.length > 0 && (
              <Typography variant="caption" sx={{ display: 'block' }}>
                {user.roles.map((role) => roleLabels[role]).join(', ')}
              </Typography>
            )}
          </Box>
        )}
        <Button color="inherit" variant="outlined" onClick={() => void signOut()}>
          Cerrar sesión
        </Button>
      </Box>
    )
  }

  return (
    <Button color="inherit" variant="outlined" onClick={() => void signIn()}>
      Iniciar sesión
    </Button>
  )
}

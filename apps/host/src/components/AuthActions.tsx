import { Box, Button, Typography } from '@mui/material'
import { useSession } from '../hooks/useSession'

/** Shows who is signed in and the sign-in or sign-out action. */
export default function AuthActions() {
  const { status, user, signIn, signOut } = useSession()

  if (status === 'loading') return null

  if (status === 'authenticated') {
    return (
      <Box sx={{ display: 'flex', alignItems: 'center', gap: 2 }}>
        {user && <Typography variant="body2">{user.fullName || user.email}</Typography>}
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
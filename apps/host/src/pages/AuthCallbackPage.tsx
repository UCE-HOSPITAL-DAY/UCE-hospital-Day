import { Box, CircularProgress } from '@mui/material'
import { Navigate } from 'react-router-dom'
import { homePathFor } from '../config/navigation'
import { useRoles } from '../hooks/useRoles'
import { useSession } from '../hooks/useSession'

/** Landing route of the sign-in redirect: waits for the code exchange, then goes to the home of the role. */
export default function AuthCallbackPage() {
  const { status } = useSession()
  const { roles } = useRoles()

  if (status === 'loading') {
    return (
      <Box sx={{ display: 'flex', justifyContent: 'center', py: 6 }}>
        <CircularProgress aria-label="Completing sign-in" />
      </Box>
    )
  }

  return <Navigate to={homePathFor(roles)} replace />
}

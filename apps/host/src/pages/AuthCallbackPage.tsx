import { Box, CircularProgress } from '@mui/material'
import { Navigate } from 'react-router-dom'
import { useSession } from '../hooks/useSession'

/** Landing route of the sign-in redirect: waits for the code exchange, then goes home. */
export default function AuthCallbackPage() {
  const { status } = useSession()

  if (status === 'loading') {
    return (
      <Box sx={{ display: 'flex', justifyContent: 'center', py: 6 }}>
        <CircularProgress aria-label="Completing sign-in" />
      </Box>
    )
  }

  return <Navigate to="/" replace />
}
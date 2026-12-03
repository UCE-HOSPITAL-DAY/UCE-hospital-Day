import { useEffect, useRef } from 'react'
import { Box, CircularProgress } from '@mui/material'
import { Outlet } from 'react-router-dom'
import { useSession } from '../hooks/useSession'

/** Renders the nested routes only for signed-in users; the rest go to Keycloak. */
export default function ProtectedRoute() {
  const { status, signIn } = useSession()
  const redirecting = useRef(false)

  useEffect(() => {
    if (status === 'unauthenticated' && !redirecting.current) {
      redirecting.current = true
      void signIn()
    }
  }, [status, signIn])

  if (status === 'authenticated') return <Outlet />

  return (
    <Box sx={{ display: 'flex', justifyContent: 'center', py: 6 }}>
      <CircularProgress aria-label="Loading session" />
    </Box>
  )
}
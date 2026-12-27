import { useEffect, useRef } from 'react'
import { Box, CircularProgress } from '@mui/material'
import { Outlet } from 'react-router-dom'
import type { UserRole } from '@uce/shared'
import { useRoles } from '../hooks/useRoles'
import { useSession } from '../hooks/useSession'
import NoAccessPage from '../pages/NoAccessPage'

export interface ProtectedRouteProps {
  /** Role required to open the nested routes; without it, any signed-in user may open them. */
  role?: UserRole
}

/**
 * Renders the nested routes only for signed-in users; the rest go to Keycloak. With a role, a user
 * without that role gets the no-access page instead, so the content of the route is never rendered
 * (DP-328). The backend still authorizes every request.
 */
export default function ProtectedRoute({ role }: ProtectedRouteProps) {
  const { status, signIn } = useSession()
  const { roles, hasRole } = useRoles()
  const redirecting = useRef(false)

  useEffect(() => {
    if (status === 'unauthenticated' && !redirecting.current) {
      redirecting.current = true
      void signIn()
    }
  }, [status, signIn])

  if (status === 'authenticated') {
    if (!role || hasRole(role)) return <Outlet />
    return <NoAccessPage reason={roles.length === 0 ? 'no-role' : 'other-role'} />
  }

  return (
    <Box sx={{ display: 'flex', justifyContent: 'center', py: 6 }}>
      <CircularProgress aria-label="Loading session" />
    </Box>
  )
}

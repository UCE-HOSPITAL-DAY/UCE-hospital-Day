import { Outlet } from 'react-router-dom'
import { menuFor } from '../config/navigation'
import { useRoles } from '../hooks/useRoles'
import AppShell from './shell/AppShell'

/** Signed-in area: the menu shows only the entries of the user's roles (DP-327). */
export default function AppLayout() {
  const { roles } = useRoles()

  return (
    <AppShell items={menuFor(roles)}>
      <Outlet />
    </AppShell>
  )
}

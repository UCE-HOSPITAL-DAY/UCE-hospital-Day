import { Outlet } from 'react-router-dom'
import { mainMenu } from '../config/navigation'
import AppShell from './shell/AppShell'

export default function AppLayout() {
  return (
    <AppShell items={mainMenu}>
      <Outlet />
    </AppShell>
  )
}

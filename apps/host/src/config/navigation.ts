import { AgendaIcon, DashboardIcon, EventIcon } from '../components/shell/icons'
import type { NavItem } from '../components/shell/types'

export const mainMenu: NavItem[] = [
  { to: '/patient', label: 'Paciente', icon: EventIcon },
  { to: '/professional', label: 'Profesional', icon: AgendaIcon },
  { to: '/admin', label: 'Administración', icon: DashboardIcon },
]

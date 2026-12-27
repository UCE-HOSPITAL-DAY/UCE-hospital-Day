import type { UserRole } from '@uce/shared'
import { AgendaIcon, DashboardIcon, EventIcon } from '../components/shell/icons'
import type { NavItem } from '../components/shell/types'

export interface RoleNavItem extends NavItem {
  /** Only users with this role see the entry. */
  role: UserRole
}

/**
 * Menu of the signed-in area. Each entry belongs to one role (DP-327), with the labels of the
 * approved design (DP-324). The other entries of that design are added with their screens.
 */
export const mainMenu: RoleNavItem[] = [
  { to: '/patient', label: 'Agendar cita', icon: EventIcon, role: 'PATIENT' },
  { to: '/professional', label: 'Agenda diaria', icon: AgendaIcon, role: 'PROFESSIONAL' },
  { to: '/admin', label: 'Resumen', icon: DashboardIcon, role: 'ADMIN' },
]

/** Menu entries that a user with these roles can see, in menu order. */
export function menuFor(roles: UserRole[]): RoleNavItem[] {
  return mainMenu.filter((item) => roles.includes(item.role))
}

/**
 * Home of the user after sign-in: the first menu entry of their roles (PATIENT, then PROFESSIONAL,
 * then ADMIN). A user without a known role goes back to the public page.
 */
export function homePathFor(roles: UserRole[]): string {
  return menuFor(roles)[0]?.to ?? '/'
}

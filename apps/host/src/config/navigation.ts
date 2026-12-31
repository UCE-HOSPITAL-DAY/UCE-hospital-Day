import type { UserRole } from '@uce/shared'
import {
  AgendaIcon,
  BlockIcon,
  ClockIcon,
  CrossIcon,
  DashboardIcon,
  EventIcon,
  HomeIcon,
  ReportIcon,
} from '../components/shell/icons'
import type { NavItem, UpcomingNavItem } from '../components/shell/types'

export interface RoleNavItem extends NavItem {
  /** Only users with this role see the entry. */
  role: UserRole
}

/**
 * Menu of the signed-in area. Each entry belongs to one role (DP-327), with the labels of the
 * approved design (DP-324). The other entries of that design are added with their screens.
 */
export const mainMenu: RoleNavItem[] = [
  { to: '/inicio', label: 'Inicio', icon: HomeIcon, role: 'PATIENT' },
  { to: '/patient', label: 'Agendar cita', icon: EventIcon, role: 'PATIENT' },
  { to: '/appointments', label: 'Mis citas', icon: ClockIcon, role: 'PATIENT' },
  { to: '/professional', label: 'Agenda diaria', icon: AgendaIcon, role: 'PROFESSIONAL' },
  { to: '/admin', label: 'Resumen', icon: DashboardIcon, role: 'ADMIN' },
  { to: '/admin/units', label: 'Servicios y médicos', icon: CrossIcon, role: 'ADMIN' },
  { to: '/admin/appointments', label: 'Citas', icon: AgendaIcon, role: 'ADMIN' },
  { to: '/admin/closed-days', label: 'Días cerrados', icon: BlockIcon, role: 'ADMIN' },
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

export interface RoleUpcomingItem extends UpcomingNavItem {
  /** Only users with this role see the entry. */
  role: UserRole
}

/** Entries of the approved design whose screens are not built yet: shown as "Pronto". */
export const upcomingMenu: RoleUpcomingItem[] = [
  { label: 'Reportes', icon: ReportIcon, role: 'ADMIN' },
]

/** Upcoming entries that a user with these roles can see, in menu order. */
export function upcomingFor(roles: UserRole[]): RoleUpcomingItem[] {
  return upcomingMenu.filter((item) => roles.includes(item.role))
}

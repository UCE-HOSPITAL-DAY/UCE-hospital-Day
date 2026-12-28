import type { ElementType } from 'react'

export interface NavItem {
  to: string
  label: string
  icon: ElementType
}

/** A menu entry whose screen is not ready yet: it is shown as "Pronto" and cannot be opened. */
export interface UpcomingNavItem {
  label: string
  icon: ElementType
}
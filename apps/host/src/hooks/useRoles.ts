import type { UserRole } from '@uce/shared'
import { useSession } from './useSession'

export interface RolesState {
  /** Known realm roles of the signed-in user; empty when nobody is signed in. */
  roles: UserRole[]
  /** True when the signed-in user has the role. */
  hasRole: (role: UserRole) => boolean
}

/**
 * Single place where the host reads the roles of the signed-in user (DP-323). The roles come from
 * the realm_access claim of the access token (see userFromOidc). They only drive what the interface
 * shows; the backend still authorizes every request.
 */
export function useRoles(): RolesState {
  const { user } = useSession()
  const roles = user?.roles ?? []
  return { roles, hasRole: (role) => roles.includes(role) }
}

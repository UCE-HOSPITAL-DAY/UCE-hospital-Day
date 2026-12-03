import type { User } from 'oidc-client-ts'
import type { UserProfile, UserRole } from '@uce/shared'

const knownRoles: UserRole[] = ['PATIENT', 'PROFESSIONAL', 'ADMIN']

/** Reads a JWT payload without verifying it: the backend validates the tokens. */
function decodeJwtPayload(token: string): Record<string, unknown> {
  try {
    const payload = token.split('.')[1]
    const base64 = payload.replace(/-/g, '+').replace(/_/g, '/')
    return JSON.parse(atob(base64)) as Record<string, unknown>
  } catch {
    return {}
  }
}

function readRoles(accessToken: string): UserRole[] {
  const claims = decodeJwtPayload(accessToken)
  const realmAccess = claims.realm_access as { roles?: string[] } | undefined
  const roles = (realmAccess?.roles ?? []).map((role) => role.toUpperCase())
  return knownRoles.filter((role) => roles.includes(role))
}

/** Maps the user returned by the OIDC library to the shared UserProfile. */
export function userFromOidc(user: User): UserProfile {
  return {
    id: user.profile.sub,
    email: user.profile.email ?? '',
    fullName: user.profile.name ?? user.profile.preferred_username ?? '',
    roles: readRoles(user.access_token),
  }
}
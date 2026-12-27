import { renderHook } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { User } from 'oidc-client-ts'
import type { UserRole } from '@uce/shared'
import { useRoles } from '../hooks/useRoles'
import { userFromOidc } from '../modules/identity/userFromOidc'

const session = vi.hoisted(() => ({ current: {} as Record<string, unknown> }))

vi.mock('../hooks/useSession', () => ({ useSession: () => session.current }))

function signedInWith(roles: UserRole[]) {
  session.current = {
    status: 'authenticated',
    user: { id: '1', email: 'ana@ejemplo.test', fullName: 'Ana Pérez', roles },
  }
}

/** Builds an unsigned access token with the given claims; the host never verifies signatures. */
function accessToken(claims: Record<string, unknown>): string {
  return `header.${btoa(JSON.stringify(claims))}.signature`
}

afterEach(() => {
  session.current = {}
})

describe('roles from the access token', () => {
  it('keeps only the known realm roles, in upper case', () => {
    const user = {
      profile: { sub: 'user-1', email: 'ana@ejemplo.test', name: 'Ana Pérez' },
      access_token: accessToken({ realm_access: { roles: ['offline_access', 'admin', 'PATIENT'] } }),
    } as unknown as User

    expect(userFromOidc(user).roles).toEqual(['PATIENT', 'ADMIN'])
  })

  it('returns no roles when the token has no realm roles', () => {
    const user = {
      profile: { sub: 'user-1' },
      access_token: accessToken({}),
    } as unknown as User

    expect(userFromOidc(user).roles).toEqual([])
  })
})

describe('useRoles', () => {
  it('exposes the roles of the signed-in user and checks them', () => {
    signedInWith(['PROFESSIONAL'])

    const { result } = renderHook(() => useRoles())

    expect(result.current.roles).toEqual(['PROFESSIONAL'])
    expect(result.current.hasRole('PROFESSIONAL')).toBe(true)
    expect(result.current.hasRole('ADMIN')).toBe(false)
  })

  it('has no roles when nobody is signed in', () => {
    session.current = { status: 'unauthenticated', user: null }

    const { result } = renderHook(() => useRoles())

    expect(result.current.roles).toEqual([])
    expect(result.current.hasRole('PATIENT')).toBe(false)
  })
})

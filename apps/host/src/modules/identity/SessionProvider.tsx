import { useCallback, useMemo } from 'react'
import type { ReactNode } from 'react'
import { useAuth } from 'react-oidc-context'
import type { UserProfile } from '@uce/shared'
import { SessionContext } from './SessionContext'
import type { SessionState, SessionStatus } from './SessionContext'
import { userFromOidc } from './userFromOidc'
import { platformAdapter } from '../../platform'
import { startDesktopSignIn, startDesktopSignOut } from '../../platform/desktop-sign-in'
import { startMobileSignIn, startMobileSignOut } from '../../platform/mobile-sign-in'
import { userManager } from '../../config/oidc'

interface SessionProviderProps {
  children: ReactNode
}


export default function SessionProvider({ children }: SessionProviderProps) {
  const {
    isLoading,
    isAuthenticated,
    user: oidcUser,
    signinRedirect,
    signoutRedirect,
  } = useAuth()
  // A token refresh creates a new OIDC user object. Keying the profile by its
  // content keeps the same `user` reference, so consumers do not re-render.
  const profileKey = oidcUser ? JSON.stringify(userFromOidc(oidcUser)) : ''
  const user = useMemo(
    () => (profileKey ? (JSON.parse(profileKey) as UserProfile) : null),
    [profileKey],
  )

  let status: SessionStatus = 'unauthenticated'
  if (isLoading) status = 'loading'
  else if (isAuthenticated) status = 'authenticated'

  const { platform } = platformAdapter
  const signIn = useCallback(() => {
    if (platform === 'desktop') return startDesktopSignIn(userManager)
    if (platform === 'mobile') return startMobileSignIn()
    return signinRedirect()
  }, [platform, signinRedirect])
  const signOut = useCallback(() => {
    if (platform === 'desktop') return startDesktopSignOut(userManager)
    if (platform === 'mobile') return startMobileSignOut(userManager)
    return signoutRedirect()
  }, [platform, signoutRedirect])

  const value = useMemo<SessionState>(
    () => ({ status, user, signIn, signOut }),
    [status, user, signIn, signOut],
  )
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>
}
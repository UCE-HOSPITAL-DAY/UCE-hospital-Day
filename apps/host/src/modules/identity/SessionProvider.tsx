import { useCallback, useMemo } from 'react'
import type { ReactNode } from 'react'
import { useAuth } from 'react-oidc-context'
import type { UserProfile } from '@uce/shared'
import { SessionContext } from './SessionContext'
import type { SessionState, SessionStatus } from './SessionContext'
import type { SystemBrowserSession } from './systemBrowserSession'
import { userFromOidc } from './userFromOidc'

interface SessionProviderProps {
  children: ReactNode
  /** Desktop sign-in through the system browser. The web uses redirects when it is absent. */
  systemBrowserSession?: SystemBrowserSession
}

export default function SessionProvider({ children, systemBrowserSession }: SessionProviderProps) {
  const { isLoading, isAuthenticated, user: oidcUser, signinRedirect, signoutRedirect } =
    useAuth()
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

  const signIn = useCallback(
    () => (systemBrowserSession ? systemBrowserSession.signIn() : signinRedirect()),
    [systemBrowserSession, signinRedirect],
  )
  const signOut = useCallback(
    () => (systemBrowserSession ? systemBrowserSession.signOut() : signoutRedirect()),
    [systemBrowserSession, signoutRedirect],
  )

  const value = useMemo<SessionState>(
    () => ({ status, user, signIn, signOut }),
    [status, user, signIn, signOut],
  )
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>
}
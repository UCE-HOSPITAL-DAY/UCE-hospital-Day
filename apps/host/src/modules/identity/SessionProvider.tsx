import { useMemo } from 'react'
import type { ReactNode } from 'react'
import { SessionContext } from './SessionContext'
import type { SessionState } from './SessionContext'

interface SessionProviderProps {
  children: ReactNode
}

/** Placeholder: real sign-in state arrives with the OIDC tickets (DP-38, DP-186). */
export default function SessionProvider({ children }: SessionProviderProps) {
  const value = useMemo<SessionState>(
    () => ({ status: 'unauthenticated', user: null }),
    [],
  )
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>
}
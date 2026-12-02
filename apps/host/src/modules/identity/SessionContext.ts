import { createContext } from 'react'
import type { UserProfile } from '@uce/shared'

export type SessionStatus = 'loading' | 'authenticated' | 'unauthenticated'

export interface SessionState {
  status: SessionStatus
  user: UserProfile | null
}

export const SessionContext = createContext<SessionState | null>(null)
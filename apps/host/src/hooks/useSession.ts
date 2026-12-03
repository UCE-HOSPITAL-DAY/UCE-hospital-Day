import { useContext } from 'react'
import { SessionContext } from '../modules/identity'
import type { SessionState } from '../modules/identity'

export function useSession(): SessionState {
  const session = useContext(SessionContext)
  if (!session) {
    throw new Error('useSession must be used inside SessionProvider')
  }
  return session
}
import type { PlatformAdapter } from './platform-adapter'
import { sessionTokenStorage } from './session-token-storage'

export const webPlatformAdapter: PlatformAdapter = {
  platform: 'web',
  tokenStorage: sessionTokenStorage,
  getSignInRedirectUri: () => `${window.location.origin}/auth/callback`,
  openExternalLink: (url) => {
    window.open(url, '_blank', 'noopener,noreferrer')
  },
}

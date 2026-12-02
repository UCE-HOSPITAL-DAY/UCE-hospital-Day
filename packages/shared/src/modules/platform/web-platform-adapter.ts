import type { PlatformAdapter, SecureTokenStorage } from './platform-adapter'

const sessionTokenStorage: SecureTokenStorage = {
  get: async (key) => window.sessionStorage.getItem(key),
  set: async (key, value) => window.sessionStorage.setItem(key, value),
  remove: async (key) => window.sessionStorage.removeItem(key),
}

export const webPlatformAdapter: PlatformAdapter = {
  platform: 'web',
  tokenStorage: sessionTokenStorage,
  getSignInRedirectUri: () => `${window.location.origin}/auth/callback`,
  openExternalLink: (url) => {
    window.open(url, '_blank', 'noopener,noreferrer')
  },
}
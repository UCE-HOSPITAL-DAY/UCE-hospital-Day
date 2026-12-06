import type { SecureTokenStorage } from './platform-adapter'

/** Token storage in the window session: cleared when the window or tab closes. */
export const sessionTokenStorage: SecureTokenStorage = {
  get: async (key) => window.sessionStorage.getItem(key),
  set: async (key, value) => window.sessionStorage.setItem(key, value),
  remove: async (key) => window.sessionStorage.removeItem(key),
}

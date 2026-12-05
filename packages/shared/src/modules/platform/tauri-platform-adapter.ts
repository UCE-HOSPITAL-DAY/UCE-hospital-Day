import { invoke } from '@tauri-apps/api/core'
import type { PlatformAdapter, SecureTokenStorage } from './platform-adapter'

/** Loopback address and path served by the desktop shell (apps/desktop/src-tauri/src/loopback.rs). */
const loopbackHost = '127.0.0.1'
const callbackPath = '/callback'

/**
 * Session storage of the desktop shell (apps/desktop/src-tauri/src/secure_storage.rs):
 * an encrypted file whose key lives in the operating-system credential store.
 * Nothing is written to the webview's local or session storage.
 */
const secureTokenStorage: SecureTokenStorage = {
  get: (key) => invoke<string | null>('secure_storage_get', { key }),
  set: (key, value) => invoke<void>('secure_storage_set', { key, value }),
  remove: (key) => invoke<void>('secure_storage_remove', { key }),
}

/**
 * Desktop (Tauri) adapter. Sign-in opens Keycloak in the system browser and the
 * code returns through a one-shot loopback listener on a dynamic port (RFC 8252).
 * Tokens are kept in operating-system secure storage.
 */
export const tauriPlatformAdapter: PlatformAdapter = {
  platform: 'desktop',
  tokenStorage: secureTokenStorage,
  // The port is only known once a sign-in starts; see systemBrowserAuth.prepareRedirectUri.
  getSignInRedirectUri: () => `http://${loopbackHost}${callbackPath}`,
  openExternalLink: (url) => invoke<void>('open_in_system_browser', { url }),
  systemBrowserAuth: {
    prepareRedirectUri: async () => {
      const port = await invoke<number>('loopback_listen')
      return `http://${loopbackHost}:${port}${callbackPath}`
    },
    authorize: (url) => invoke<string>('loopback_authorize', { url }),
  },
}

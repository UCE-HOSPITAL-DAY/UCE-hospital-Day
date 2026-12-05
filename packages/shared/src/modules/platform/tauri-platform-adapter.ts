import { invoke } from '@tauri-apps/api/core'
import type { PlatformAdapter } from './platform-adapter'
import { sessionTokenStorage } from './session-token-storage'

/** Loopback address and path served by the desktop shell (apps/desktop/src-tauri/src/loopback.rs). */
const loopbackHost = '127.0.0.1'
const callbackPath = '/callback'

/**
 * Desktop (Tauri) adapter. Sign-in opens Keycloak in the system browser and the
 * code returns through a one-shot loopback listener on a dynamic port (RFC 8252).
 * Tokens stay in session storage until secure storage is added (DP-277).
 */
export const tauriPlatformAdapter: PlatformAdapter = {
  platform: 'desktop',
  tokenStorage: sessionTokenStorage,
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

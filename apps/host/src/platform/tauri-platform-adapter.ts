import { invoke } from '@tauri-apps/api/core'
import { sessionTokenStorage } from '@uce/shared'
import type { PlatformAdapter } from '@uce/shared'

/** Loopback address and path served by the desktop shell (apps/desktop/src-tauri/src/loopback.rs). */
export const LOOPBACK_HOST = '127.0.0.1'
export const CALLBACK_PATH = '/callback'

/**
 * Everything that changes when the web runs inside the desktop shell (Tauri).
 * Tokens stay in session storage until secure storage is added (DP-277).
 */
export const tauriPlatformAdapter: PlatformAdapter = {
  platform: 'desktop',
  tokenStorage: sessionTokenStorage,
  // The port is only known once a sign-in starts; see startDesktopSignIn.
  getSignInRedirectUri: () => `http://${LOOPBACK_HOST}${CALLBACK_PATH}`,
  openExternalLink: (url) => invoke<void>('open_in_system_browser', { url }),
}

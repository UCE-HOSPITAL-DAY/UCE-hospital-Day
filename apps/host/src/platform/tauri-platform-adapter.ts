import { invoke } from '@tauri-apps/api/core'
import { sessionTokenStorage } from '@uce/shared'
import type { PlatformAdapter, SecureTokenStorage } from '@uce/shared'
import { persistDesktopSession } from '../config/session'

/** Loopback address and path served by the desktop shell (apps/desktop/src-tauri/src/loopback.rs). */
export const LOOPBACK_HOST = '127.0.0.1'
export const CALLBACK_PATH = '/callback'

/**
 * Secure storage of the desktop shell (apps/desktop/src-tauri/src/secure_storage.rs): an encrypted
 * file whose key lives in the operating-system credential store. It only accepts the desktop OIDC
 * user key, oidc.user:<authority>:hospital-desktop.
 */
const secureTokenStorage: SecureTokenStorage = {
  get: (key) => invoke<string | null>('secure_storage_get', { key }),
  set: (key, value) => invoke<void>('secure_storage_set', { key, value }),
  remove: (key) => invoke<void>('secure_storage_remove', { key }),
}

/**
 * Everything that changes when the web runs inside the desktop shell (Tauri).
 * With a persistent session, tokens go to the secure storage of the shell; otherwise they stay in
 * the window's session storage and end when the app closes.
 */
export const tauriPlatformAdapter: PlatformAdapter = {
  platform: 'desktop',
  tokenStorage: persistDesktopSession ? secureTokenStorage : sessionTokenStorage,
  // The port is only known once a sign-in starts; see startDesktopSignIn.
  getSignInRedirectUri: () => `http://${LOOPBACK_HOST}${CALLBACK_PATH}`,
  openExternalLink: (url) => invoke<void>('open_in_system_browser', { url }),
}

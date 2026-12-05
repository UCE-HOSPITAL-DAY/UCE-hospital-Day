import { UserManager, WebStorageStateStore } from 'oidc-client-ts'
import type { OidcProviderSettings, PlatformAdapter } from '@uce/shared'
import { SystemBrowserNavigator } from './SystemBrowserNavigator'

/**
 * Creates the OIDC user manager for the platform. The web keeps the library
 * defaults. System-browser clients keep the user and the sign-in state (PKCE
 * verifier) in session storage, never in local storage, until DP-277.
 */
export function createUserManager(
  settings: OidcProviderSettings,
  adapter: PlatformAdapter,
): UserManager {
  if (!adapter.systemBrowserAuth) return new UserManager(settings)

  const sessionStore = new WebStorageStateStore({ store: window.sessionStorage })
  return new UserManager(
    { ...settings, userStore: sessionStore, stateStore: sessionStore },
    undefined,
    new SystemBrowserNavigator(adapter.systemBrowserAuth),
  )
}

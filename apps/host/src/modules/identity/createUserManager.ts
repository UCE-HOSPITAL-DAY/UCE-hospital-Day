import { UserManager, WebStorageStateStore } from 'oidc-client-ts'
import type { OidcProviderSettings, PlatformAdapter } from '@uce/shared'
import { SystemBrowserNavigator } from './SystemBrowserNavigator'
import { TokenStorageStateStore } from './TokenStorageStateStore'

interface UserManagerOptions {
  /** Desktop only: keep the session when the app restarts. */
  persistSession: boolean
}

/**
 * Creates the OIDC user manager for the platform. The web keeps the library
 * defaults. System-browser clients (desktop) keep the user in the adapter's
 * secure token storage and only the short-lived sign-in state (PKCE verifier)
 * in session storage; nothing goes to local storage.
 */
export function createUserManager(
  settings: OidcProviderSettings,
  adapter: PlatformAdapter,
  { persistSession }: UserManagerOptions,
): UserManager {
  if (!adapter.systemBrowserAuth) return new UserManager(settings)

  // Same key as UserManager uses for the signed-in user.
  const userKey = `user:${settings.authority}:${settings.client_id}`
  return new UserManager(
    {
      ...settings,
      userStore: new TokenStorageStateStore(adapter.tokenStorage, {
        clearOnStart: persistSession ? [] : [userKey],
      }),
      stateStore: new WebStorageStateStore({ store: window.sessionStorage }),
    },
    undefined,
    new SystemBrowserNavigator(adapter.systemBrowserAuth),
  )
}

import { buildOidcSettings } from '@uce/shared'
import { UserManager, WebStorageStateStore } from 'oidc-client-ts'
import { platformAdapter } from '../platform'
import { SystemBrowserNavigator } from '../platform/desktop-sign-in'
import { SecureStateStore } from '../platform/secure-state-store'

const authority = import.meta.env.VITE_OIDC_AUTHORITY as string | undefined

if (!authority) {
  throw new Error('VITE_OIDC_AUTHORITY is not set. Copy .env.example to .env.')
}

export const oidcSettings = buildOidcSettings(platformAdapter, authority)

/**
 * On desktop, the login runs in the system browser and the session and the sign-in state (PKCE
 * verifier) stay in session storage, never in local storage, until DP-277.
 */
function createDesktopUserManager(): UserManager {
  const sessionStore = new WebStorageStateStore({ store: window.sessionStorage })
  return new UserManager(
    { ...oidcSettings, userStore: sessionStore, stateStore: sessionStore },
    undefined,
    new SystemBrowserNavigator(),
  )
}

/** On mobile, the session goes to secure storage; on the web, it remains as it always has been. */
export const userManager =
  platformAdapter.platform === 'desktop'
    ? createDesktopUserManager()
    : new UserManager({
        ...oidcSettings,
        userStore:
          platformAdapter.platform === 'mobile'
            ? new SecureStateStore(platformAdapter.tokenStorage)
            : undefined,
      })

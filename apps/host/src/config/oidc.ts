import { buildOidcSettings } from '@uce/shared'
import { UserManager, WebStorageStateStore } from 'oidc-client-ts'
import { platformAdapter } from '../platform'
import { SystemBrowserNavigator } from '../platform/desktop-sign-in'
import { SecureStateStore } from '../platform/secure-state-store'
import { persistDesktopSession } from './session'

const authority = import.meta.env.VITE_OIDC_AUTHORITY as string | undefined

if (!authority) {
  throw new Error('VITE_OIDC_AUTHORITY is not set. Copy .env.example to .env.')
}

export const oidcSettings = buildOidcSettings(platformAdapter, authority)

/**
 * On desktop, the login runs in the system browser. With a persistent session, the user goes to
 * secure storage, as on mobile; otherwise it stays in session storage. The short-lived sign-in
 * state (PKCE verifier) always stays in session storage. Nothing goes to local storage.
 */
function createDesktopUserManager(): UserManager {
  const sessionStore = new WebStorageStateStore({ store: window.sessionStorage })
  return new UserManager(
    {
      ...oidcSettings,
      userStore: persistDesktopSession
        ? new SecureStateStore(platformAdapter.tokenStorage)
        : sessionStore,
      stateStore: sessionStore,
    },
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

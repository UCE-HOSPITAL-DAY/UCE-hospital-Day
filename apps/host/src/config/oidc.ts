import { buildOidcSettings } from '@uce/shared'
import { UserManager } from 'oidc-client-ts'
import { platformAdapter } from '../platform'
import { SecureStateStore } from '../platform/secure-state-store'

const authority = import.meta.env.VITE_OIDC_AUTHORITY as string | undefined

if (!authority) {
  throw new Error('VITE_OIDC_AUTHORITY is not set. Copy .env.example to .env.')
}

export const oidcSettings = buildOidcSettings(platformAdapter, authority)

/** On mobile, the session goes to secure storage; on the web, it remains as it always has been. */
export const userManager = new UserManager({
  ...oidcSettings,
  userStore:
    platformAdapter.platform === 'mobile'
      ? new SecureStateStore(platformAdapter.tokenStorage)
      : undefined,
})
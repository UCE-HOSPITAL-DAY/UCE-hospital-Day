import { buildOidcSettings } from '@uce/shared'
import { UserManager } from 'oidc-client-ts'
import { platformAdapter } from '../platform'

const authority = import.meta.env.VITE_OIDC_AUTHORITY as string | undefined

if (!authority) {
  throw new Error('VITE_OIDC_AUTHORITY is not set. Copy .env.example to .env.')
}

export const oidcSettings = buildOidcSettings(platformAdapter, authority)

/** The application’s sole session manager; it is shared by AuthProvider and mobile login */
export const userManager = new UserManager(oidcSettings)
import { buildOidcSettings, webPlatformAdapter } from '@uce/shared'

const authority = import.meta.env.VITE_OIDC_AUTHORITY as string | undefined

if (!authority) {
  throw new Error('VITE_OIDC_AUTHORITY is not set. Copy .env.example to .env.')
}

export const oidcSettings = buildOidcSettings(webPlatformAdapter, authority)
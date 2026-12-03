import type { PlatformName } from '../modules/platform'

export interface OidcClientSettings {
  clientId: string
  scope: string
  /** Fixed redirect URI. Web builds it from the current origin instead. */
  redirectUri?: string
}

/** Public PKCE clients: there is no client secret anywhere in the repository. */
export const oidcClients: Record<PlatformName, OidcClientSettings> = {
  web: { clientId: 'hospital-web', scope: 'openid profile email' },
  desktop: {
    clientId: 'hospital-desktop',
    scope: 'openid profile email',
    redirectUri: 'http://127.0.0.1/callback',
  },
  mobile: {
    clientId: 'hospital-mobile',
    scope: 'openid profile email',
    redirectUri: 'com.uce.dayhospital:/oauth2redirect',
  },
}
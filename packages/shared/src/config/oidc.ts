import type { PlatformAdapter,PlatformName } from '../modules/platform'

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
    // Base loopback URI. Each sign-in adds the dynamic port of its listener;
    // Keycloak accepts any port for a loopback IP literal (RFC 8252).
    redirectUri: 'http://127.0.0.1/callback',
  },
  mobile: {
    clientId: 'hospital-mobile',
    scope: 'openid profile email',
    redirectUri: 'com.uce.dayhospital:/oauth2redirect',
  },
  }
 
  
  /** Settings accepted by the OIDC client library (authorization code + PKCE). */
  export interface OidcProviderSettings {
  authority: string
  client_id: string
  redirect_uri: string
  scope: string
  response_type: 'code'
}
/** Builds the provider settings for the platform the adapter runs on. */
export function buildOidcSettings(
  adapter: PlatformAdapter,
  authority: string,
): OidcProviderSettings {
  const client = oidcClients[adapter.platform]
  return {
    authority,
    client_id: client.clientId,
    redirect_uri: client.redirectUri ?? adapter.getSignInRedirectUri(),
    scope: client.scope,
    response_type: 'code',
  }
}
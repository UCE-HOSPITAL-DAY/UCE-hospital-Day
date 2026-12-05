import type { UserManager } from 'oidc-client-ts'
import type { PlatformAdapter, SystemBrowserAuth } from '@uce/shared'

export interface SystemBrowserSession {
  signIn(): Promise<void>
  signOut(): Promise<void>
}

/** Sign-in and sign-out for clients that use the system browser (desktop). */
export function createSystemBrowserSession(
  userManager: UserManager,
  auth: SystemBrowserAuth,
  openExternalLink: PlatformAdapter['openExternalLink'],
): SystemBrowserSession {
  return {
    async signIn() {
      const redirectUri = await auth.prepareRedirectUri()
      await userManager.signinPopup({ redirect_uri: redirectUri })
    },

    async signOut() {
      const user = await userManager.getUser()
      if (!user) return

      // Signing out locally must not depend on the network.
      try {
        await userManager.revokeTokens(['refresh_token'])
      } catch {
        // The refresh token expires on its own; continue with the sign-out.
      }
      await userManager.removeUser()

      // Ends the Keycloak session in the system browser, so the next sign-in asks for credentials.
      const endSession = await userManager.metadataService.getEndSessionEndpoint()
      if (endSession && user.id_token) {
        const url = new URL(endSession)
        url.searchParams.set('id_token_hint', user.id_token)
        url.searchParams.set('client_id', userManager.settings.client_id)
        await openExternalLink(url.toString())
      }
    },
  }
}

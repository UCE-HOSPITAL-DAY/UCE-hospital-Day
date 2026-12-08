import { App } from '@capacitor/app'
import { Browser } from '@capacitor/browser'
import { OidcClient } from 'oidc-client-ts'
import type { UserManager } from 'oidc-client-ts'
import { oidcSettings } from '../config/oidc'

const REDIRECT_PREFIX = 'com.uce.dayhospital:/oauth2redirect'

/** Open the Keycloak login in the system browser  */
export async function startMobileSignIn(): Promise<void> {
  const client = new OidcClient(oidcSettings)
  const request = await client.createSigninRequest({})
  await Browser.open({ url: request.url })
}

/** Listen for the "return" from the browser and complete the login process */
export async function listenForSignInRedirect(userManager: UserManager) {
  return App.addListener('appUrlOpen', async ({ url }) => {
    if (!url.startsWith(REDIRECT_PREFIX)) return
    try {
      await Browser.close()
    } catch {
      // On Android, the tab closes on its own.
    }
    await userManager.signinRedirectCallback(url)
  })
}
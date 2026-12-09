import { App } from '@capacitor/app'
import { Browser } from '@capacitor/browser'
import { OidcClient } from 'oidc-client-ts'
import type { UserManager } from 'oidc-client-ts'
import { oidcSettings } from '../config/oidc'

const SIGN_IN_REDIRECT = 'com.uce.dayhospital:/oauth2redirect'
/** Where Keycloak sends the browser after logging out. Registered in the hospital-mobile client. */
export const SIGN_OUT_REDIRECT = 'com.uce.dayhospital:/logout'

/** Open the Keycloak login in the system browser  */
export async function startMobileSignIn(): Promise<void> {
  const client = new OidcClient(oidcSettings)
  const request = await client.createSigninRequest({})
  await Browser.open({ url: request.url })
}

/**
 * Sign out on Android: forget the local session and also end the Keycloak session in the system
 * browser, so the next sign-in asks for credentials again.
 */
export async function startMobileSignOut(userManager: UserManager): Promise<void> {
  const user = await userManager.getUser()
  // The local session is removed first, so the app is signed out even if the browser fails.
  await userManager.removeUser()
  if (!user?.id_token) return
  try {
    const client = new OidcClient(oidcSettings)
    const request = await client.createSignoutRequest({
      id_token_hint: user.id_token,
      post_logout_redirect_uri: SIGN_OUT_REDIRECT,
    })
    await Browser.open({ url: request.url })
  } catch (error) {
    console.error('Could not end the Keycloak session in the browser', error)
  }
}

/** The same URL can arrive twice (launch URL and appUrlOpen); handle it only once. */
let lastHandledUrl: string | null = null

async function closeBrowser(): Promise<void> {
  try {
    await Browser.close()
  } catch {
    // On Android, the tab closes on its own.
  }
}

/** Handle a deep link that brings the user back from the browser. */
async function handleRedirectUrl(userManager: UserManager, url: string): Promise<void> {
  if (url === lastHandledUrl) return
  if (url.startsWith(SIGN_OUT_REDIRECT)) {
    lastHandledUrl = url
    await closeBrowser()
    return
  }
  if (!url.startsWith(SIGN_IN_REDIRECT)) return
  lastHandledUrl = url
  await closeBrowser()
  try {
    await userManager.signinRedirectCallback(url)
  } catch (error) {
    // For example, the user cancelled the login or the link was already used. Log it instead of
    // leaving an unhandled error; the current session, if any, is kept as it is.
    console.error('The sign-in could not be completed', error)
  }
}

/** Listen for the "return" from the browser and complete the login or logout process */
export async function listenForSignInRedirect(userManager: UserManager) {
  const handle = await App.addListener('appUrlOpen', ({ url }) => {
    void handleRedirectUrl(userManager, url)
  })
  // If Android closed the app while the user was in the browser, the app restarts with the URL.
  const launch = await App.getLaunchUrl()
  if (launch?.url) await handleRedirectUrl(userManager, launch.url)
  return handle
}

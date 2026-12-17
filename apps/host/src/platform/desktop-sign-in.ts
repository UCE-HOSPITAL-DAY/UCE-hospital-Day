import { invoke } from '@tauri-apps/api/core'
import type { INavigator, IWindow, NavigateParams, NavigateResponse, UserManager } from 'oidc-client-ts'
import { CALLBACK_PATH, LOOPBACK_HOST, tauriPlatformAdapter } from './tauri-platform-adapter'

/**
 * oidc-client-ts navigator that runs the authorization request in the system browser instead of a
 * popup. The shell returns the callback URL received by its loopback listener.
 */
export class SystemBrowserNavigator implements INavigator {
  async prepare(): Promise<IWindow> {
    return {
      navigate: async ({ url }: NavigateParams): Promise<NavigateResponse> => ({
        url: await invoke<string>('loopback_authorize', { url }),
      }),
      // The system browser tab is not ours to close.
      close: () => {},
    }
  }

  // The callback reaches the app through the loopback listener, not a popup window.
  async callback(): Promise<void> {}
}

/**
 * Open the Keycloak login in the system browser. The shell binds a one-shot listener on a dynamic
 * port; Keycloak accepts any port for a loopback IP literal (RFC 8252).
 */
export async function startDesktopSignIn(userManager: UserManager): Promise<void> {
  const port = await invoke<number>('loopback_listen')
  await userManager.signinPopup({ redirect_uri: `http://${LOOPBACK_HOST}:${port}${CALLBACK_PATH}` })
}

/**
 * Sign out on desktop: revoke the refresh token, forget the local session and end the Keycloak
 * session in the system browser, so the next sign-in asks for credentials again.
 */
export async function startDesktopSignOut(userManager: UserManager): Promise<void> {
  const user = await userManager.getUser()
  if (!user) return

  // Signing out locally must not depend on the network.
  try {
    await userManager.revokeTokens(['refresh_token'])
  } catch {
    // The refresh token expires on its own; continue with the sign-out.
  }
  await userManager.removeUser()

  const endSession = await userManager.metadataService.getEndSessionEndpoint()
  if (endSession && user.id_token) {
    const url = new URL(endSession)
    url.searchParams.set('id_token_hint', user.id_token)
    url.searchParams.set('client_id', userManager.settings.client_id)
    await tauriPlatformAdapter.openExternalLink(url.toString())
  }
}

import type { INavigator, IWindow, NavigateParams, NavigateResponse } from 'oidc-client-ts'
import type { SystemBrowserAuth } from '@uce/shared'

/**
 * oidc-client-ts navigator that runs the authorization request in the system
 * browser instead of a popup, and hands the callback URL back to the library.
 */
export class SystemBrowserNavigator implements INavigator {
  private readonly auth: SystemBrowserAuth

  constructor(auth: SystemBrowserAuth) {
    this.auth = auth
  }

  async prepare(): Promise<IWindow> {
    const auth = this.auth
    return {
      navigate: async ({ url }: NavigateParams): Promise<NavigateResponse> => ({
        url: await auth.authorize(url),
      }),
      // The system browser tab is not ours to close.
      close: () => {},
    }
  }

  // The callback reaches the app through the loopback listener, not a popup window.
  async callback(): Promise<void> {}
}

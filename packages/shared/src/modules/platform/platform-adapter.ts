export type PlatformName = 'web' | 'desktop' | 'mobile'

/** Secure storage for tokens. Each client provides its own implementation. */
export interface SecureTokenStorage {
  get(key: string): Promise<string | null>
  set(key: string, value: string): Promise<void>
  remove(key: string): Promise<void>
}

/**
 * Sign-in through the system browser, for native clients that must not show the
 * identity provider inside their own window.
 */
export interface SystemBrowserAuth {
  /** Starts a one-shot callback listener and returns the redirect URI to send to the identity provider. */
  prepareRedirectUri(): Promise<string>
  /** Opens the authorization URL in the system browser and resolves with the callback URL it returns to. */
  authorize(url: string): Promise<string>
}

/** Everything that differs between web, Tauri and Capacitor. */
export interface PlatformAdapter {
  readonly platform: PlatformName
  readonly tokenStorage: SecureTokenStorage
  getSignInRedirectUri(): string
  openExternalLink(url: string): void | Promise<void>
  /** Present only on clients that sign in through the system browser. */
  readonly systemBrowserAuth?: SystemBrowserAuth
}

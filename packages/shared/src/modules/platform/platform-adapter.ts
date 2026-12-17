export type PlatformName = 'web' | 'desktop' | 'mobile'

/** Secure storage for tokens. Each client provides its own implementation. */
export interface SecureTokenStorage {
  get(key: string): Promise<string | null>
  set(key: string, value: string): Promise<void>
  remove(key: string): Promise<void>
}

/** Everything that differs between web, Tauri and Capacitor. */
export interface PlatformAdapter {
  readonly platform: PlatformName
  readonly tokenStorage: SecureTokenStorage
  getSignInRedirectUri(): string
  openExternalLink(url: string): void | Promise<void>
}
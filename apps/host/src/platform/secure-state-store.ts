import type { SecureTokenStorage } from '@uce/shared'

/**
 * It instructs oidc-client-ts to save the session in secure storage.
 */
export class SecureStateStore {
  private readonly prefix = 'oidc.'
  private readonly knownKeys = new Set<string>()
  private readonly storage: SecureTokenStorage

  constructor(storage: SecureTokenStorage) {
    this.storage = storage
  }

  async set(key: string, value: string): Promise<void> {
    this.knownKeys.add(key)
    await this.storage.set(this.prefix + key, value)
  }

  async get(key: string): Promise<string | null> {
    return this.storage.get(this.prefix + key)
  }

  async remove(key: string): Promise<string | null> {
    const value = await this.get(key)
    this.knownKeys.delete(key)
    await this.storage.remove(this.prefix + key)
    return value
  }

  async getAllKeys(): Promise<string[]> {
    return Array.from(this.knownKeys)
  }
}
import type { StateStore } from 'oidc-client-ts'
import type { SecureTokenStorage } from '@uce/shared'

/** Same prefix as the library's WebStorageStateStore, so api/client.ts reads the same key. */
const keyPrefix = 'oidc.'

interface TokenStorageStateStoreOptions {
  /** Keys (without prefix) deleted before the first read, so the session does not survive a restart. */
  clearOnStart?: string[]
}

/** oidc-client-ts store backed by the platform's token storage (operating-system secure storage on desktop). */
export class TokenStorageStateStore implements StateStore {
  private readonly storage: SecureTokenStorage
  private readonly ready: Promise<void>

  constructor(storage: SecureTokenStorage, { clearOnStart = [] }: TokenStorageStateStoreOptions = {}) {
    this.storage = storage
    this.ready = Promise.all(clearOnStart.map((key) => storage.remove(keyPrefix + key))).then(
      () => undefined,
    )
  }

  async set(key: string, value: string): Promise<void> {
    await this.ready
    await this.storage.set(keyPrefix + key, value)
  }

  async get(key: string): Promise<string | null> {
    await this.ready
    return this.storage.get(keyPrefix + key)
  }

  async remove(key: string): Promise<string | null> {
    await this.ready
    const value = await this.storage.get(keyPrefix + key)
    await this.storage.remove(keyPrefix + key)
    return value
  }

  /** The library only lists keys of the state store, never of the user store. */
  async getAllKeys(): Promise<string[]> {
    return []
  }
}

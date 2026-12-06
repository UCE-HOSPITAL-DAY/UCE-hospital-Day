import { describe, expect, it, vi } from 'vitest'
import type { SecureTokenStorage } from '@uce/shared'
import { TokenStorageStateStore } from '../modules/identity'

function memoryTokenStorage(initial: Record<string, string> = {}) {
  const values = new Map(Object.entries(initial))
  const storage: SecureTokenStorage = {
    get: vi.fn(async (key: string) => values.get(key) ?? null),
    set: vi.fn(async (key: string, value: string) => {
      values.set(key, value)
    }),
    remove: vi.fn(async (key: string) => {
      values.delete(key)
    }),
  }
  return { storage, values }
}

describe('TokenStorageStateStore', () => {
  it('uses the oidc. prefix that api/client.ts reads', async () => {
    const { storage, values } = memoryTokenStorage()
    const store = new TokenStorageStateStore(storage)

    await store.set('user:authority:client', 'tokens')

    expect(values.get('oidc.user:authority:client')).toBe('tokens')
    await expect(store.get('user:authority:client')).resolves.toBe('tokens')
  })

  it('removes a value and returns it, as oidc-client-ts expects', async () => {
    const { storage, values } = memoryTokenStorage({ 'oidc.user:a:b': 'tokens' })
    const store = new TokenStorageStateStore(storage)

    await expect(store.remove('user:a:b')).resolves.toBe('tokens')
    expect(values.has('oidc.user:a:b')).toBe(false)
  })

  it('clears the configured keys before the first read', async () => {
    const { storage } = memoryTokenStorage({ 'oidc.user:a:b': 'saved' })
    const store = new TokenStorageStateStore(storage, { clearOnStart: ['user:a:b'] })

    await expect(store.get('user:a:b')).resolves.toBeNull()
  })
})

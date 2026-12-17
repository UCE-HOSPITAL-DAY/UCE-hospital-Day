import { describe, expect, it } from 'vitest'
import type { SecureTokenStorage } from '@uce/shared'
import { SecureStateStore } from '../platform/secure-state-store'

function createMemoryStorage() {
  const data = new Map<string, string>()
  const storage: SecureTokenStorage = {
    get: async (key) => data.get(key) ?? null,
    set: async (key, value) => {
      data.set(key, value)
    },
    remove: async (key) => {
      data.delete(key)
    },
  }
  return { data, storage }
}

describe('SecureStateStore', () => {
  it('saves values under the oidc. prefix and reads them back', async () => {
    const { data, storage } = createMemoryStorage()
    const store = new SecureStateStore(storage)

    await store.set('user:authority:client', '{"access_token":"abc"}')

    expect(data.get('oidc.user:authority:client')).toBe('{"access_token":"abc"}')
    expect(await store.get('user:authority:client')).toBe('{"access_token":"abc"}')
  })

  it('returns null for a key that was never saved', async () => {
    const { storage } = createMemoryStorage()
    expect(await new SecureStateStore(storage).get('missing')).toBeNull()
  })

  it('removes a value and returns what it held', async () => {
    const { data, storage } = createMemoryStorage()
    const store = new SecureStateStore(storage)
    await store.set('key', 'value')

    expect(await store.remove('key')).toBe('value')
    expect(data.has('oidc.key')).toBe(false)
    expect(await store.getAllKeys()).toEqual([])
  })

  it('lists the keys that are currently saved', async () => {
    const { storage } = createMemoryStorage()
    const store = new SecureStateStore(storage)
    await store.set('a', '1')
    await store.set('b', '2')

    expect(await store.getAllKeys()).toEqual(['a', 'b'])
  })
})
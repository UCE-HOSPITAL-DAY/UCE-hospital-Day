import { afterEach, describe, expect, it, vi } from 'vitest'
import { selectPlatformAdapter, tauriPlatformAdapter, webPlatformAdapter } from '@uce/shared'

const { invoke } = vi.hoisted(() => ({ invoke: vi.fn() }))

vi.mock('@tauri-apps/api/core', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@tauri-apps/api/core')>()),
  invoke,
}))

type TauriGlobal = typeof globalThis & { isTauri?: boolean }

describe('platform adapter selection', () => {
  afterEach(() => {
    delete (globalThis as TauriGlobal).isTauri
    invoke.mockReset()
  })

  it('uses the web adapter in a regular browser', () => {
    expect(selectPlatformAdapter()).toBe(webPlatformAdapter)
  })

  it('uses the Tauri adapter inside the desktop shell', () => {
    ;(globalThis as TauriGlobal).isTauri = true
    expect(selectPlatformAdapter()).toBe(tauriPlatformAdapter)
  })
})

describe('Tauri platform adapter', () => {
  afterEach(() => invoke.mockReset())

  it('builds the loopback redirect URI with the port of the listener', async () => {
    invoke.mockResolvedValueOnce(53123)
    await expect(tauriPlatformAdapter.systemBrowserAuth?.prepareRedirectUri()).resolves.toBe(
      'http://127.0.0.1:53123/callback',
    )
    expect(invoke).toHaveBeenCalledWith('loopback_listen')
  })

  it('returns the callback URL received by the shell', async () => {
    invoke.mockResolvedValueOnce('http://127.0.0.1:53123/callback?code=abc&state=xyz')
    await expect(
      tauriPlatformAdapter.systemBrowserAuth?.authorize('http://localhost:8081/auth'),
    ).resolves.toBe('http://127.0.0.1:53123/callback?code=abc&state=xyz')
    expect(invoke).toHaveBeenCalledWith('loopback_authorize', { url: 'http://localhost:8081/auth' })
  })

  it('keeps tokens in the secure storage of the desktop shell', async () => {
    const key = 'oidc.user:http://localhost:8081/realms/uce-day-hospital:hospital-desktop'
    invoke.mockResolvedValue(null)

    await tauriPlatformAdapter.tokenStorage.set(key, 'tokens')
    await tauriPlatformAdapter.tokenStorage.get(key)
    await tauriPlatformAdapter.tokenStorage.remove(key)

    expect(invoke.mock.calls).toEqual([
      ['secure_storage_set', { key, value: 'tokens' }],
      ['secure_storage_get', { key }],
      ['secure_storage_remove', { key }],
    ])
  })

  it('opens external links in the system browser', async () => {
    invoke.mockResolvedValueOnce(undefined)
    await tauriPlatformAdapter.openExternalLink('https://example.com')
    expect(invoke).toHaveBeenCalledWith('open_in_system_browser', { url: 'https://example.com' })
  })
})

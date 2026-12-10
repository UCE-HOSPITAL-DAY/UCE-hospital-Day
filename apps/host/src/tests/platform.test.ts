import { afterEach, describe, expect, it, vi } from 'vitest'
import { webPlatformAdapter } from '@uce/shared'
import { capacitorPlatformAdapter } from '../platform/capacitor-platform-adapter'
import { tauriPlatformAdapter } from '../platform/tauri-platform-adapter'

const { invoke, isNativePlatform } = vi.hoisted(() => ({
  invoke: vi.fn(),
  isNativePlatform: vi.fn(() => false),
}))

vi.mock('@tauri-apps/api/core', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@tauri-apps/api/core')>()),
  invoke,
}))

vi.mock('@capacitor/core', async (importOriginal) => {
  const original = await importOriginal<typeof import('@capacitor/core')>()
  return { ...original, Capacitor: { ...original.Capacitor, isNativePlatform } }
})

type TauriGlobal = typeof globalThis & { isTauri?: boolean }

/** The adapter is chosen once, when the module loads. */
async function loadPlatformAdapter() {
  vi.resetModules()
  return (await import('../platform')).platformAdapter
}

describe('platform adapter selection', () => {
  afterEach(() => {
    delete (globalThis as TauriGlobal).isTauri
    isNativePlatform.mockReturnValue(false)
  })

  it('uses the web adapter in a regular browser', async () => {
    expect((await loadPlatformAdapter()).platform).toBe(webPlatformAdapter.platform)
  })

  it('uses the Capacitor adapter inside the Android app', async () => {
    isNativePlatform.mockReturnValue(true)
    expect((await loadPlatformAdapter()).platform).toBe(capacitorPlatformAdapter.platform)
  })

  it('uses the Tauri adapter inside the desktop shell, before checking Capacitor', async () => {
    ;(globalThis as TauriGlobal).isTauri = true
    isNativePlatform.mockReturnValue(true)
    expect((await loadPlatformAdapter()).platform).toBe(tauriPlatformAdapter.platform)
  })
})

describe('Tauri platform adapter', () => {
  afterEach(() => invoke.mockReset())

  it('uses the base loopback redirect URI until a sign-in picks a port', () => {
    expect(tauriPlatformAdapter.getSignInRedirectUri()).toBe('http://127.0.0.1/callback')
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

  it('keeps tokens in session storage when the session must not persist', async () => {
    const key = 'oidc.user:http://localhost:8081/realms/uce-day-hospital:hospital-desktop'
    vi.stubEnv('VITE_DESKTOP_PERSIST_SESSION', 'false')
    vi.resetModules()
    const { tauriPlatformAdapter: adapter } = await import('../platform/tauri-platform-adapter')

    await adapter.tokenStorage.set(key, 'tokens')

    expect(window.sessionStorage.getItem(key)).toBe('tokens')
    expect(invoke).not.toHaveBeenCalled()
    vi.unstubAllEnvs()
    window.sessionStorage.clear()
  })

  it('opens external links in the system browser', async () => {
    invoke.mockResolvedValueOnce(undefined)
    await tauriPlatformAdapter.openExternalLink('https://example.com')
    expect(invoke).toHaveBeenCalledWith('open_in_system_browser', { url: 'https://example.com' })
  })
})

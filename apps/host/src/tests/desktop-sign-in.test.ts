import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import type { User, UserManager } from 'oidc-client-ts'
import {
  startDesktopSignIn,
  startDesktopSignOut,
  SystemBrowserNavigator,
} from '../platform/desktop-sign-in'

const { invoke, apiClientOptions } = vi.hoisted(() => ({
  invoke: vi.fn(),
  apiClientOptions: {} as { getAccessToken?: () => Promise<string | null> },
}))

vi.mock('@tauri-apps/api/core', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@tauri-apps/api/core')>()),
  invoke,
}))

// Keep the options api/client.ts passes, to call its getAccessToken directly.
vi.mock('@uce/shared', async (importOriginal) => {
  const original = await importOriginal<typeof import('@uce/shared')>()
  return {
    ...original,
    createApiClient: (options: Parameters<typeof original.createApiClient>[0]) => {
      Object.assign(apiClientOptions, options)
      return original.createApiClient(options)
    },
  }
})

type TauriGlobal = typeof globalThis & { isTauri?: boolean }

// Run platform/index and config/oidc as they run inside the desktop shell.
beforeAll(() => {
  ;(globalThis as TauriGlobal).isTauri = true
})
afterAll(() => {
  delete (globalThis as TauriGlobal).isTauri
})

afterEach(() => {
  invoke.mockReset()
  window.sessionStorage.clear()
  window.localStorage.clear()
})

describe('SystemBrowserNavigator', () => {
  it('opens the authorization URL in the system browser and returns the callback URL', async () => {
    invoke.mockResolvedValueOnce('http://127.0.0.1:53123/callback?code=abc&state=xyz')
    const window = await new SystemBrowserNavigator().prepare()

    await expect(window.navigate({ url: 'http://localhost:8081/auth?x=1' })).resolves.toEqual({
      url: 'http://127.0.0.1:53123/callback?code=abc&state=xyz',
    })
    expect(invoke).toHaveBeenCalledWith('loopback_authorize', {
      url: 'http://localhost:8081/auth?x=1',
    })
  })

  it('propagates a failed sign-in', async () => {
    invoke.mockRejectedValueOnce('Sign-in timed out')
    const window = await new SystemBrowserNavigator().prepare()

    await expect(window.navigate({ url: 'http://localhost:8081/auth' })).rejects.toBe(
      'Sign-in timed out',
    )
  })
})

/** Key the user manager uses for the signed-in user (without the store prefix). */
const userKey = 'user:http://localhost:8081/realms/uce-day-hospital:hospital-desktop'
/** The only key secure_storage.rs accepts: oidc.user:<authority>:hospital-desktop. */
const secureStorageKey = `oidc.${userKey}`

/** config/oidc and the adapter read VITE_DESKTOP_PERSIST_SESSION once, when they load. */
async function loadDesktopOidc(persistSession: 'true' | 'false') {
  vi.stubEnv('VITE_DESKTOP_PERSIST_SESSION', persistSession)
  vi.resetModules()
  return import('../config/oidc')
}

describe('desktop user manager', () => {
  afterEach(() => vi.unstubAllEnvs())

  it('uses the hospital-desktop client with the loopback redirect URI', async () => {
    const { userManager } = await loadDesktopOidc('true')

    expect(userManager.settings.client_id).toBe('hospital-desktop')
    expect(userManager.settings.redirect_uri).toBe('http://127.0.0.1/callback')
  })

  describe('with a persistent session', () => {
    it('keeps the user in the secure storage of the shell under the allowed key', async () => {
      invoke.mockResolvedValue(undefined)
      const { userManager } = await loadDesktopOidc('true')

      await userManager.settings.userStore.set(userKey, 'tokens')
      await userManager.settings.stateStore.set('pkce', 'verifier')

      expect(invoke).toHaveBeenCalledWith('secure_storage_set', {
        key: secureStorageKey,
        value: 'tokens',
      })
      expect(window.sessionStorage.getItem('oidc.pkce')).toBe('verifier')
      expect(window.sessionStorage.length).toBe(1)
      expect(window.localStorage.length).toBe(0)
    })

    it('restores the saved session', async () => {
      invoke.mockResolvedValue('saved')
      const { userManager } = await loadDesktopOidc('true')

      await expect(userManager.settings.userStore.get(userKey)).resolves.toBe('saved')
      expect(invoke).toHaveBeenCalledWith('secure_storage_get', { key: secureStorageKey })
    })

    it('deletes the saved session on sign-out', async () => {
      invoke.mockResolvedValue(null)
      const { userManager } = await loadDesktopOidc('true')

      await userManager.removeUser()

      expect(invoke).toHaveBeenCalledWith('secure_storage_remove', { key: secureStorageKey })
    })

    it('lets the API client read the access token from the secure storage', async () => {
      invoke.mockResolvedValue(JSON.stringify({ access_token: 'desktop-token' }))
      await loadDesktopOidc('true')
      await import('../api/client')

      await expect(apiClientOptions.getAccessToken?.()).resolves.toBe('desktop-token')
      expect(invoke).toHaveBeenCalledWith('secure_storage_get', { key: secureStorageKey })
    })
  })

  describe('without a persistent session', () => {
    it('keeps the user and the sign-in state in session storage only', async () => {
      const { userManager } = await loadDesktopOidc('false')
      const { platformAdapter } = await import('../platform')

      await userManager.settings.userStore.set(userKey, 'tokens')
      await userManager.settings.stateStore.set('pkce', 'verifier')

      expect(window.sessionStorage.getItem(secureStorageKey)).toBe('tokens')
      await expect(platformAdapter.tokenStorage.get(secureStorageKey)).resolves.toBe('tokens')
      expect(window.localStorage.length).toBe(0)
      expect(invoke).not.toHaveBeenCalled()
    })
  })
})

function fakeUserManager(user: Partial<User> | null) {
  return {
    settings: { client_id: 'hospital-desktop' },
    signinPopup: vi.fn().mockResolvedValue(user),
    getUser: vi.fn().mockResolvedValue(user),
    revokeTokens: vi.fn().mockResolvedValue(undefined),
    removeUser: vi.fn().mockResolvedValue(undefined),
    metadataService: {
      getEndSessionEndpoint: vi
        .fn()
        .mockResolvedValue(
          'http://localhost:8081/realms/uce-day-hospital/protocol/openid-connect/logout',
        ),
    },
  }
}

describe('startDesktopSignIn', () => {
  it('signs in with the loopback redirect URI on the port of this attempt', async () => {
    invoke.mockResolvedValueOnce(53123)
    const userManager = fakeUserManager(null)

    await startDesktopSignIn(userManager as unknown as UserManager)

    expect(invoke).toHaveBeenCalledWith('loopback_listen')
    expect(userManager.signinPopup).toHaveBeenCalledWith({
      redirect_uri: 'http://127.0.0.1:53123/callback',
    })
  })
})

describe('startDesktopSignOut', () => {
  it('signs out locally and ends the Keycloak session in the system browser', async () => {
    const userManager = fakeUserManager({ id_token: 'id-token', refresh_token: 'refresh' })

    await startDesktopSignOut(userManager as unknown as UserManager)

    expect(userManager.revokeTokens).toHaveBeenCalledWith(['refresh_token'])
    expect(userManager.removeUser).toHaveBeenCalled()
    const [command, args] = invoke.mock.calls[0] as [string, { url: string }]
    expect(command).toBe('open_in_system_browser')
    const url = new URL(args.url)
    expect(url.pathname).toBe('/realms/uce-day-hospital/protocol/openid-connect/logout')
    expect(url.searchParams.get('id_token_hint')).toBe('id-token')
    expect(url.searchParams.get('client_id')).toBe('hospital-desktop')
  })

  it('still signs out locally when the token revocation fails', async () => {
    const userManager = fakeUserManager({ id_token: 'id-token', refresh_token: 'refresh' })
    userManager.revokeTokens.mockRejectedValueOnce(new Error('offline'))

    await startDesktopSignOut(userManager as unknown as UserManager)

    expect(userManager.removeUser).toHaveBeenCalled()
  })
})

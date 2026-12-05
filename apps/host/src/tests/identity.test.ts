import { afterEach, describe, expect, it, vi } from 'vitest'
import type { User, UserManager } from 'oidc-client-ts'
import type {
  OidcProviderSettings,
  PlatformAdapter,
  SecureTokenStorage,
  SystemBrowserAuth,
} from '@uce/shared'
import { webPlatformAdapter } from '@uce/shared'
import {
  createSystemBrowserSession,
  createUserManager,
  SystemBrowserNavigator,
} from '../modules/identity'

const settings: OidcProviderSettings = {
  authority: 'http://localhost:8081/realms/uce-day-hospital',
  client_id: 'hospital-desktop',
  redirect_uri: 'http://127.0.0.1/callback',
  scope: 'openid profile email',
  response_type: 'code',
}

function fakeAuth(callbackUrl = 'http://127.0.0.1:53123/callback?code=abc&state=xyz') {
  return {
    prepareRedirectUri: vi.fn().mockResolvedValue('http://127.0.0.1:53123/callback'),
    authorize: vi.fn().mockResolvedValue(callbackUrl),
  } satisfies SystemBrowserAuth
}

afterEach(() => {
  window.sessionStorage.clear()
  window.localStorage.clear()
})

describe('SystemBrowserNavigator', () => {
  it('opens the authorization URL in the system browser and returns the callback URL', async () => {
    const auth = fakeAuth()
    const window = await new SystemBrowserNavigator(auth).prepare()

    await expect(window.navigate({ url: 'http://localhost:8081/auth?x=1' })).resolves.toEqual({
      url: 'http://127.0.0.1:53123/callback?code=abc&state=xyz',
    })
    expect(auth.authorize).toHaveBeenCalledWith('http://localhost:8081/auth?x=1')
  })

  it('propagates a failed sign-in', async () => {
    const auth = fakeAuth()
    auth.authorize.mockRejectedValueOnce('Sign-in timed out')
    const window = await new SystemBrowserNavigator(auth).prepare()

    await expect(window.navigate({ url: 'http://localhost:8081/auth' })).rejects.toBe(
      'Sign-in timed out',
    )
  })
})

function memoryTokenStorage(initial: Record<string, string> = {}) {
  const values = new Map(Object.entries(initial))
  return {
    values,
    get: vi.fn(async (key: string) => values.get(key) ?? null),
    set: vi.fn(async (key: string, value: string) => {
      values.set(key, value)
    }),
    remove: vi.fn(async (key: string) => {
      values.delete(key)
    }),
  } satisfies SecureTokenStorage & { values: Map<string, string> }
}

const desktopUserKey =
  'oidc.user:http://localhost:8081/realms/uce-day-hospital:hospital-desktop'

describe('createUserManager', () => {
  it('keeps the desktop user in the secure token storage, never in web storage', async () => {
    const tokenStorage = memoryTokenStorage()
    const desktop: PlatformAdapter = {
      ...webPlatformAdapter,
      tokenStorage,
      systemBrowserAuth: fakeAuth(),
    }
    const userManager = createUserManager(settings, desktop, { persistSession: true })

    await userManager.settings.userStore.set(
      'user:http://localhost:8081/realms/uce-day-hospital:hospital-desktop',
      'tokens',
    )
    await userManager.settings.stateStore.set('pkce', 'verifier')

    expect(tokenStorage.values.get(desktopUserKey)).toBe('tokens')
    expect(window.sessionStorage.getItem('oidc.pkce')).toBe('verifier')
    expect(window.sessionStorage.length).toBe(1)
    expect(window.localStorage.length).toBe(0)
  })

  it('restores the saved desktop session when persistence is on', async () => {
    const tokenStorage = memoryTokenStorage({ [desktopUserKey]: 'saved' })
    const desktop: PlatformAdapter = { ...webPlatformAdapter, tokenStorage, systemBrowserAuth: fakeAuth() }
    const userManager = createUserManager(settings, desktop, { persistSession: true })

    await expect(
      userManager.settings.userStore.get(
        'user:http://localhost:8081/realms/uce-day-hospital:hospital-desktop',
      ),
    ).resolves.toBe('saved')
    expect(tokenStorage.remove).not.toHaveBeenCalled()
  })

  it('deletes the saved desktop session on start when persistence is off', async () => {
    const tokenStorage = memoryTokenStorage({ [desktopUserKey]: 'saved' })
    const desktop: PlatformAdapter = { ...webPlatformAdapter, tokenStorage, systemBrowserAuth: fakeAuth() }
    const userManager = createUserManager(settings, desktop, { persistSession: false })

    await expect(
      userManager.settings.userStore.get(
        'user:http://localhost:8081/realms/uce-day-hospital:hospital-desktop',
      ),
    ).resolves.toBeNull()
    expect(tokenStorage.remove).toHaveBeenCalledWith(desktopUserKey)
  })

  it('deletes the saved desktop session on sign-out', async () => {
    const tokenStorage = memoryTokenStorage({ [desktopUserKey]: 'saved' })
    const desktop: PlatformAdapter = { ...webPlatformAdapter, tokenStorage, systemBrowserAuth: fakeAuth() }
    const userManager = createUserManager(settings, desktop, { persistSession: true })

    await userManager.removeUser()

    expect(tokenStorage.remove).toHaveBeenCalledWith(desktopUserKey)
    expect(tokenStorage.values.has(desktopUserKey)).toBe(false)
  })

  it('keeps the library defaults on the web', async () => {
    const userManager = createUserManager(
      { ...settings, client_id: 'hospital-web' },
      webPlatformAdapter,
      { persistSession: false },
    )

    await userManager.settings.userStore.set('user', 'tokens')

    expect(window.sessionStorage.getItem('oidc.user')).toBe('tokens')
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

describe('createSystemBrowserSession', () => {
  it('signs in with the loopback redirect URI of this attempt', async () => {
    const userManager = fakeUserManager(null)
    const session = createSystemBrowserSession(
      userManager as unknown as UserManager,
      fakeAuth(),
      vi.fn(),
    )

    await session.signIn()

    expect(userManager.signinPopup).toHaveBeenCalledWith({
      redirect_uri: 'http://127.0.0.1:53123/callback',
    })
  })

  it('signs out locally and ends the Keycloak session in the system browser', async () => {
    const userManager = fakeUserManager({ id_token: 'id-token', refresh_token: 'refresh' })
    const openExternalLink = vi.fn()
    const session = createSystemBrowserSession(
      userManager as unknown as UserManager,
      fakeAuth(),
      openExternalLink,
    )

    await session.signOut()

    expect(userManager.revokeTokens).toHaveBeenCalledWith(['refresh_token'])
    expect(userManager.removeUser).toHaveBeenCalled()
    const url = new URL(openExternalLink.mock.calls[0][0] as string)
    expect(url.pathname).toBe('/realms/uce-day-hospital/protocol/openid-connect/logout')
    expect(url.searchParams.get('id_token_hint')).toBe('id-token')
    expect(url.searchParams.get('client_id')).toBe('hospital-desktop')
  })

  it('still signs out locally when the token revocation fails', async () => {
    const userManager = fakeUserManager({ id_token: 'id-token', refresh_token: 'refresh' })
    userManager.revokeTokens.mockRejectedValueOnce(new Error('offline'))
    const session = createSystemBrowserSession(
      userManager as unknown as UserManager,
      fakeAuth(),
      vi.fn(),
    )

    await session.signOut()

    expect(userManager.removeUser).toHaveBeenCalled()
  })
})

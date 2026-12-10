import { afterEach, describe, expect, it, vi } from 'vitest'
import type { User, UserManager } from 'oidc-client-ts'
import {
  startDesktopSignIn,
  startDesktopSignOut,
  SystemBrowserNavigator,
} from '../platform/desktop-sign-in'

const { invoke } = vi.hoisted(() => ({ invoke: vi.fn() }))

vi.mock('@tauri-apps/api/core', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@tauri-apps/api/core')>()),
  invoke,
}))

// Run config/oidc as it runs inside the desktop shell.
vi.mock('../platform', async () => ({
  platformAdapter: (await import('../platform/tauri-platform-adapter')).tauriPlatformAdapter,
}))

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

describe('desktop user manager', () => {
  it('uses the hospital-desktop client with the loopback redirect URI', async () => {
    const { userManager } = await import('../config/oidc')

    expect(userManager.settings.client_id).toBe('hospital-desktop')
    expect(userManager.settings.redirect_uri).toBe('http://127.0.0.1/callback')
  })

  it('keeps the sign-in state and the user out of local storage', async () => {
    const { userManager } = await import('../config/oidc')

    await userManager.settings.stateStore.set('pkce', 'verifier')
    await userManager.settings.userStore.set('user', 'tokens')

    expect(window.sessionStorage.getItem('oidc.pkce')).toBe('verifier')
    expect(window.sessionStorage.getItem('oidc.user')).toBe('tokens')
    expect(window.localStorage.length).toBe(0)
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

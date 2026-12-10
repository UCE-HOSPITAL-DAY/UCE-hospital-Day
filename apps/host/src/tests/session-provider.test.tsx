import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { PlatformName } from '@uce/shared'
import { SessionProvider } from '../modules/identity'
import AuthActions from '../components/AuthActions'

const auth = vi.hoisted(() => ({
  isLoading: false,
  isAuthenticated: false,
  user: null as unknown,
  signinRedirect: vi.fn(),
  signoutRedirect: vi.fn(),
}))
const platformAdapter = vi.hoisted(() => ({ platform: 'web' as PlatformName }))
const desktop = vi.hoisted(() => ({
  startDesktopSignIn: vi.fn().mockResolvedValue(undefined),
  startDesktopSignOut: vi.fn().mockResolvedValue(undefined),
}))
const mobile = vi.hoisted(() => ({
  startMobileSignIn: vi.fn().mockResolvedValue(undefined),
  startMobileSignOut: vi.fn().mockResolvedValue(undefined),
}))

vi.mock('react-oidc-context', () => ({ useAuth: () => auth }))
vi.mock('../platform', () => ({ platformAdapter }))
vi.mock('../platform/desktop-sign-in', () => desktop)
vi.mock('../platform/mobile-sign-in', () => mobile)
vi.mock('../config/oidc', () => ({ userManager: {} }))

afterEach(() => {
  cleanup()
  auth.isAuthenticated = false
  auth.user = null
  platformAdapter.platform = 'web'
  vi.clearAllMocks()
})

function renderActions(platform: PlatformName) {
  platformAdapter.platform = platform
  render(
    <SessionProvider>
      <AuthActions />
    </SessionProvider>,
  )
}

function signInAsPatient() {
  auth.isAuthenticated = true
  auth.user = {
    access_token: 'x.e30.y',
    profile: { sub: '1', email: 'patient@example.com', name: 'Test Patient' },
  }
}

describe('SessionProvider', () => {
  it('keeps the redirect flow on the web', () => {
    renderActions('web')

    fireEvent.click(screen.getByRole('button', { name: 'Iniciar sesión' }))

    expect(auth.signinRedirect).toHaveBeenCalled()
    expect(desktop.startDesktopSignIn).not.toHaveBeenCalled()
    expect(mobile.startMobileSignIn).not.toHaveBeenCalled()
  })

  it('signs in through the system browser on desktop', () => {
    renderActions('desktop')

    fireEvent.click(screen.getByRole('button', { name: 'Iniciar sesión' }))

    expect(desktop.startDesktopSignIn).toHaveBeenCalled()
    expect(auth.signinRedirect).not.toHaveBeenCalled()
  })

  it('signs out through the system browser on desktop', () => {
    signInAsPatient()
    renderActions('desktop')

    fireEvent.click(screen.getByRole('button', { name: 'Cerrar sesión' }))

    expect(desktop.startDesktopSignOut).toHaveBeenCalled()
    expect(auth.signoutRedirect).not.toHaveBeenCalled()
  })

  it('keeps the mobile sign-in on Android', () => {
    renderActions('mobile')

    fireEvent.click(screen.getByRole('button', { name: 'Iniciar sesión' }))

    expect(mobile.startMobileSignIn).toHaveBeenCalled()
    expect(desktop.startDesktopSignIn).not.toHaveBeenCalled()
  })
})

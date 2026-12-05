import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { SessionProvider } from '../modules/identity'
import type { SystemBrowserSession } from '../modules/identity'
import AuthActions from '../components/AuthActions'

const auth = vi.hoisted(() => ({
  isLoading: false,
  isAuthenticated: false,
  user: null as unknown,
  signinRedirect: vi.fn(),
  signoutRedirect: vi.fn(),
}))

vi.mock('react-oidc-context', () => ({ useAuth: () => auth }))

afterEach(() => {
  cleanup()
  auth.isAuthenticated = false
  auth.user = null
  vi.clearAllMocks()
})

function renderActions(systemBrowserSession?: SystemBrowserSession) {
  render(
    <SessionProvider systemBrowserSession={systemBrowserSession}>
      <AuthActions />
    </SessionProvider>,
  )
}

describe('SessionProvider sign-in', () => {
  it('uses the system browser on desktop', () => {
    const session = { signIn: vi.fn().mockResolvedValue(undefined), signOut: vi.fn() }
    renderActions(session)

    fireEvent.click(screen.getByRole('button', { name: 'Iniciar sesión' }))

    expect(session.signIn).toHaveBeenCalled()
    expect(auth.signinRedirect).not.toHaveBeenCalled()
  })

  it('keeps the redirect flow on the web', () => {
    renderActions()

    fireEvent.click(screen.getByRole('button', { name: 'Iniciar sesión' }))

    expect(auth.signinRedirect).toHaveBeenCalled()
  })

  it('signs out through the system browser session on desktop', () => {
    auth.isAuthenticated = true
    auth.user = {
      access_token: 'x.e30.y',
      profile: { sub: '1', email: 'patient@example.com', name: 'Test Patient' },
    }
    const session = { signIn: vi.fn(), signOut: vi.fn().mockResolvedValue(undefined) }
    renderActions(session)

    fireEvent.click(screen.getByRole('button', { name: 'Cerrar sesión' }))

    expect(session.signOut).toHaveBeenCalled()
    expect(auth.signoutRedirect).not.toHaveBeenCalled()
  })
})

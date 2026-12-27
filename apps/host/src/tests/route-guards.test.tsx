import { cleanup, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { UserRole } from '@uce/shared'
import App from '../App'
import ProtectedRoute from '../components/ProtectedRoute'

const session = vi.hoisted(() => ({ current: {} as Record<string, unknown> }))

vi.mock('../hooks/useSession', () => ({ useSession: () => session.current }))

function signedInWith(roles: UserRole[]) {
  session.current = {
    status: 'authenticated',
    user: { id: '1', email: 'ana@ejemplo.test', fullName: 'Ana Pérez', roles },
    signIn: vi.fn(),
    signOut: vi.fn(),
  }
}

function renderGuarded(path: string) {
  render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route element={<ProtectedRoute role="PATIENT" />}>
          <Route path="/patient" element={<p>Contenido paciente</p>} />
        </Route>
        <Route element={<ProtectedRoute role="ADMIN" />}>
          <Route path="/admin" element={<p>Contenido administración</p>} />
        </Route>
      </Routes>
    </MemoryRouter>,
  )
}

afterEach(() => {
  cleanup()
  window.history.pushState({}, '', '/')
})

describe('ProtectedRoute with a role', () => {
  it('renders the route for a user with the role', () => {
    signedInWith(['PATIENT'])
    renderGuarded('/patient')

    expect(screen.getByText('Contenido paciente')).toBeTruthy()
  })

  it('never renders a route of another role and shows the no-access page', () => {
    signedInWith(['PATIENT'])
    renderGuarded('/admin')

    expect(screen.queryByText('Contenido administración')).toBeNull()
    expect(screen.getByRole('heading', { name: 'Sin acceso' })).toBeTruthy()
    expect(screen.getByRole('link', { name: 'Ir a mi inicio' }).getAttribute('href')).toBe('/patient')
  })

  it('explains to a user without roles why the page is closed', () => {
    signedInWith([])
    renderGuarded('/patient')

    expect(screen.queryByText('Contenido paciente')).toBeNull()
    expect(screen.getByRole('heading', { name: 'Tu cuenta aún no tiene un rol' })).toBeTruthy()
    expect(screen.getByRole('link', { name: 'Ir a mi inicio' }).getAttribute('href')).toBe('/')
  })

  it('sends a visitor to sign in without rendering the route', () => {
    const signIn = vi.fn()
    session.current = { status: 'unauthenticated', user: null, signIn, signOut: vi.fn() }
    renderGuarded('/patient')

    expect(screen.queryByText('Contenido paciente')).toBeNull()
    expect(signIn).toHaveBeenCalledOnce()
  })
})

describe('application routes', () => {
  it.each([
    ['/patient', 'PROFESSIONAL'],
    ['/professional', 'ADMIN'],
    ['/admin', 'PATIENT'],
  ] as const)('protects %s from a %s', (path, role) => {
    signedInWith([role])
    window.history.pushState({}, '', path)
    render(<App />)

    expect(screen.getByRole('heading', { name: 'Sin acceso' })).toBeTruthy()
  })
})

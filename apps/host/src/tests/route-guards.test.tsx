import { cleanup, render, screen, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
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
    expect(screen.getByRole('link', { name: 'Ir a mi inicio' }).getAttribute('href')).toBe('/inicio')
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

describe('application routes by role (DP-330)', () => {
  beforeEach(() => {
    // Wide screen, so the side menu is always visible.
    window.matchMedia = ((query: string) => ({
      matches: query.includes('min-width'),
      media: query,
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
    })) as unknown as typeof window.matchMedia
  })

  const ownMenus = {
    PATIENT: [['/inicio', 'Inicio'], ['/patient', 'Agendar cita'], ['/appointments', 'Mis citas']],
    PROFESSIONAL: [['/professional', 'Agenda diaria']],
    ADMIN: [
      ['/admin', 'Resumen'],
      ['/admin/units', 'Servicios y médicos'],
      ['/admin/appointments', 'Citas'],
      ['/admin/closed-days', 'Días cerrados'],
    ],
  }

  it.each([
    ['/payments/success', 'Recibimos tu pago'],
    ['/payments/cancel', 'No completaste el pago'],
  ])('opens %s for a PATIENT, where Stripe sends the patient back', (path, title) => {
    signedInWith(['PATIENT'])
    window.history.pushState({}, '', path)
    render(<App />)

    expect(screen.getByText(title)).toBeTruthy()
  })

  it.each([
    ['PATIENT', '/professional', '/inicio'],
    ['PATIENT', '/admin', '/inicio'],
    ['PATIENT', '/admin/units', '/inicio'],
    ['PATIENT', '/admin/professionals', '/inicio'],
    ['PATIENT', '/admin/professionals/professional-1/schedules', '/inicio'],
    ['PATIENT', '/admin/appointments', '/inicio'],
    ['PATIENT', '/admin/closed-days', '/inicio'],
    ['PROFESSIONAL', '/patient', '/professional'],
    ['PROFESSIONAL', '/appointments', '/professional'],
    ['PROFESSIONAL', '/admin', '/professional'],
    ['PROFESSIONAL', '/admin/units', '/professional'],
    ['PROFESSIONAL', '/admin/professionals', '/professional'],
    ['PROFESSIONAL', '/admin/professionals/professional-1/schedules', '/professional'],
    ['PROFESSIONAL', '/admin/appointments', '/professional'],
    ['PROFESSIONAL', '/admin/closed-days', '/professional'],
    ['ADMIN', '/patient', '/admin'],
    ['ADMIN', '/appointments', '/admin'],
    ['ADMIN', '/professional', '/admin'],
    ['PROFESSIONAL', '/payments/success', '/professional'],
    ['ADMIN', '/payments/cancel', '/admin'],
  ] as const)('keeps a %s out of %s and offers its own home', (role, foreignPath, home) => {
    signedInWith([role])
    window.history.pushState({}, '', foreignPath)
    render(<App />)

    expect(screen.getByRole('heading', { name: 'Sin acceso' })).toBeTruthy()
    expect(screen.getByRole('link', { name: 'Ir a mi inicio' }).getAttribute('href')).toBe(home)
    const menu = within(screen.getByRole('navigation', { name: 'Principal' })).getAllByRole('link')
    expect(menu.map((link) => [link.getAttribute('href'), link.textContent])).toEqual(ownMenus[role])
  })
})

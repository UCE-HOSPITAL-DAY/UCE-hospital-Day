import { cleanup, render, screen, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ThemeProvider } from '@mui/material'
import type { UserRole } from '@uce/shared'
import AppLayout from '../components/AppLayout'
import { homePathFor, menuFor, upcomingFor } from '../config/navigation'
import AuthCallbackPage from '../pages/AuthCallbackPage'
import { theme } from '../styles/theme'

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

beforeEach(() => {
  // Wide screen, so the side menu is always visible.
  window.matchMedia = ((query: string) => ({
    matches: query.includes('min-width'),
    media: query,
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
  })) as unknown as typeof window.matchMedia
})

afterEach(cleanup)

describe('menu and home by role', () => {
  it('gives each role only its own entry and home', () => {
    expect(menuFor(['PATIENT']).map((item) => item.to)).toEqual(['/inicio', '/patient', '/appointments'])
    expect(menuFor(['PROFESSIONAL']).map((item) => item.to)).toEqual(['/professional'])
    expect(menuFor(['ADMIN']).map((item) => item.to)).toEqual([
      '/admin',
      '/admin/units',
      '/admin/appointments',
      '/admin/closed-days',
    ])
    expect(homePathFor(['PROFESSIONAL'])).toBe('/professional')
  })

  it('keeps the menu order for a user with several roles and lands on the first one', () => {
    expect(menuFor(['ADMIN', 'PATIENT']).map((item) => item.to)).toEqual([
      '/inicio',
      '/patient',
      '/appointments',
      '/admin',
      '/admin/units',
      '/admin/appointments',
      '/admin/closed-days',
    ])
    expect(homePathFor(['ADMIN', 'PATIENT'])).toBe('/inicio')
  })

  it('sends a user without a known role back to the public page', () => {
    expect(menuFor([])).toEqual([])
    expect(homePathFor([])).toBe('/')
  })
})

describe('signed-in menu', () => {
  it.each([
    ['PATIENT', '/inicio', [['/inicio', 'Inicio'], ['/patient', 'Agendar cita'], ['/appointments', 'Mis citas']]],
    ['PROFESSIONAL', '/professional', [['/professional', 'Agenda diaria']]],
    [
      'ADMIN',
      '/admin',
      [
        ['/admin', 'Resumen'],
        ['/admin/units', 'Servicios y médicos'],
        ['/admin/appointments', 'Citas'],
        ['/admin/closed-days', 'Días cerrados'],
      ],
    ],
  ] as const)('shows a %s only its own entries, with the approved labels', (role, path, entries) => {
    signedInWith([role])
    render(
      <ThemeProvider theme={theme}>
        <MemoryRouter initialEntries={[path]}>
          <Routes>
            <Route element={<AppLayout />}>
              <Route path={path} element={<p>Contenido</p>} />
            </Route>
          </Routes>
        </MemoryRouter>
      </ThemeProvider>,
    )

    const links = within(screen.getByRole('navigation', { name: 'Principal' })).getAllByRole('link')
    expect(links.map((link) => [link.getAttribute('href'), link.textContent])).toEqual(entries)
  })
})

describe('upcoming menu entries', () => {
  it('gives only an ADMIN the entries whose screens are not built yet', () => {
    expect(upcomingFor(['ADMIN']).map((item) => item.label)).toEqual(['Reportes'])
    expect(upcomingFor(['PATIENT'])).toEqual([])
    expect(upcomingFor(['PROFESSIONAL'])).toEqual([])
  })

  it('shows them to an ADMIN as "Pronto" entries that cannot be opened', () => {
    signedInWith(['ADMIN'])
    render(
      <ThemeProvider theme={theme}>
        <MemoryRouter initialEntries={['/admin']}>
          <Routes>
            <Route element={<AppLayout />}>
              <Route path="/admin" element={<p>Contenido</p>} />
            </Route>
          </Routes>
        </MemoryRouter>
      </ThemeProvider>,
    )

    const menu = within(screen.getByRole('navigation', { name: 'Principal' }))
    expect(menu.getAllByRole('link').map((link) => link.getAttribute('href'))).toEqual([
      '/admin',
      '/admin/units',
      '/admin/appointments',
      '/admin/closed-days',
    ])
    const entry = menu.getByRole('button', { name: /Reportes/ })
    expect(entry.getAttribute('aria-disabled')).toBe('true')
    expect(within(entry).getByText('Pronto')).toBeTruthy()
  })
})

describe('active menu entry', () => {
  it('marks only the entry of the open screen, not the one whose path is its prefix', () => {
    signedInWith(['ADMIN'])
    render(
      <ThemeProvider theme={theme}>
        <MemoryRouter initialEntries={['/admin/units']}>
          <Routes>
            <Route element={<AppLayout />}>
              <Route path="/admin/units" element={<p>Contenido</p>} />
            </Route>
          </Routes>
        </MemoryRouter>
      </ThemeProvider>,
    )

    const links = within(screen.getByRole('navigation', { name: 'Principal' })).getAllByRole('link')
    const current = links.filter((link) => link.getAttribute('aria-current') === 'page')
    expect(current.map((link) => link.getAttribute('href'))).toEqual(['/admin/units'])
  })
})

describe('after sign-in', () => {
  it.each([
    ['PATIENT', 'Inicio paciente'],
    ['PROFESSIONAL', 'Inicio profesional'],
    ['ADMIN', 'Inicio administración'],
  ] as const)('lands a %s on its own home', (role, home) => {
    signedInWith([role])
    render(
      <MemoryRouter initialEntries={['/auth/callback']}>
        <Routes>
          <Route path="/auth/callback" element={<AuthCallbackPage />} />
          <Route path="/inicio" element={<p>Inicio paciente</p>} />
          <Route path="/professional" element={<p>Inicio profesional</p>} />
          <Route path="/admin" element={<p>Inicio administración</p>} />
        </Routes>
      </MemoryRouter>,
    )

    expect(screen.getByText(home)).toBeTruthy()
  })
})

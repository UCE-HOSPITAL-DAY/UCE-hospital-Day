import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ThemeProvider } from '@mui/material'
import AppShell from '../components/shell/AppShell'
import { MAIN_CONTENT_ID } from '../components/shell/layout'
import { EventIcon, HomeIcon } from '../components/shell/icons'
import { theme } from '../styles/theme'

vi.mock('../hooks/useSession', () => ({
  useSession: () => ({ status: 'unauthenticated', user: null, signIn: vi.fn(), signOut: vi.fn() }),
}))

const items = [
  { to: '/', label: 'Inicio', icon: HomeIcon },
  { to: '/patient', label: 'Agendar cita', icon: EventIcon },
]

function renderShell(path = '/patient', desktop = false) {
  window.matchMedia = ((query: string) => ({
    matches: desktop && query.includes('min-width'),
    media: query,
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
  })) as unknown as typeof window.matchMedia
  return render(
    <ThemeProvider theme={theme}>
      <MemoryRouter initialEntries={[path]}>
        <AppShell items={items}>
          <p>Contenido</p>
        </AppShell>
      </MemoryRouter>
    </ThemeProvider>,
  )
}

afterEach(cleanup)

describe('AppShell', () => {
  it('shows the brand, the content landmark and a skip link', () => {
    renderShell()
    expect(screen.getByRole('link', { name: /hospital del día uce/i })).toBeTruthy()
    expect(screen.getByRole('main').id).toBe(MAIN_CONTENT_ID)
    expect(screen.getByRole('link', { name: 'Saltar al contenido' }).getAttribute('href')).toBe(
      `#${MAIN_CONTENT_ID}`,
    )
  })

  it('keeps the menu closed on small screens until the menu button is used', () => {
    renderShell()
    expect(screen.queryByRole('navigation', { name: 'Principal' })).toBeNull()
    fireEvent.click(screen.getByRole('button', { name: 'Abrir menú' }))
    expect(screen.getByRole('navigation', { name: 'Principal' })).toBeTruthy()
  })

  it('shows the permanent menu without a menu button on wide screens and marks the current page', () => {
    renderShell('/patient', true)
    expect(screen.queryByRole('button', { name: 'Abrir menú' })).toBeNull()
    const nav = screen.getByRole('navigation', { name: 'Principal' })
    expect(within(nav).getAllByRole('link')).toHaveLength(items.length)
    expect(within(nav).getByRole('link', { name: 'Agendar cita' }).getAttribute('aria-current')).toBe('page')
    expect(within(nav).getByRole('link', { name: 'Inicio' }).getAttribute('aria-current')).toBeNull()
  })

  it('closes the menu after choosing an entry on small screens', async () => {
    renderShell()
    fireEvent.click(screen.getByRole('button', { name: 'Abrir menú' }))
    fireEvent.click(screen.getByRole('link', { name: 'Inicio' }))
    await waitFor(() => expect(screen.queryByRole('link', { name: 'Agendar cita' })).toBeNull())
  })

  it('shows the open mobile menu above the header', () => {
    renderShell()
    fireEvent.click(screen.getByRole('button', { name: 'Abrir menú' }))
    const zIndexOf = (element: Element | null) => Number(window.getComputedStyle(element as Element).zIndex)
    const header = screen.getByRole('banner', { hidden: true })
    const menuRoot = screen.getByRole('navigation', { name: 'Principal' }).closest('.MuiDrawer-root')
    expect(zIndexOf(menuRoot)).toBeGreaterThan(zIndexOf(header))
  })
})

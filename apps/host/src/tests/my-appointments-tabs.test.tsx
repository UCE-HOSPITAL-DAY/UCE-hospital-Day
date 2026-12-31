import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { AppointmentStatus, AppointmentSummary } from '@uce/shared'
import MyAppointmentsPage from '../pages/MyAppointmentsPage'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({ getMyAppointments: vi.fn() }))

vi.mock('../api/client', () => ({ apiClient }))

const minute = 60_000

/** An appointment of 15 minutes that starts the given minutes from now. */
function appointment(minutesToStart: number, status: AppointmentStatus): AppointmentSummary {
  const start = Date.now() + minutesToStart * minute
  return {
    appointmentId: `${status}${minutesToStart}`,
    professionalId: 'pro-1',
    careUnitId: 'unit-1',
    start: new Date(start).toISOString(),
    end: new Date(start + 15 * minute).toISOString(),
    status,
    billingMode: 'FREE_STUDENT',
  }
}

async function renderPage(items: AppointmentSummary[], totalItems = items.length) {
  apiClient.getMyAppointments.mockResolvedValue({ items, page: 0, size: 10, totalItems })
  await renderTabs()
}

/** Renders the page with an API that splits the appointments into pages. */
async function renderPages(all: AppointmentSummary[]) {
  apiClient.getMyAppointments.mockImplementation((page: number, size: number) =>
    Promise.resolve({ items: all.slice(page * size, (page + 1) * size), page, size, totalItems: all.length }),
  )
  await renderTabs()
}

async function renderTabs() {
  render(
    <ThemeProvider theme={theme}>
      <MyAppointmentsPage />
    </ThemeProvider>,
  )
  await screen.findByRole('tablist', { name: 'Tus citas' })
}

/** The statuses in the open tab, without the pagination buttons, which are list items too. */
function statuses() {
  return within(screen.getByRole('tabpanel'))
    .getAllByRole('listitem')
    .map((item) => item.querySelector('.MuiChip-label')?.textContent)
}

beforeEach(() => apiClient.getMyAppointments.mockReset())
afterEach(cleanup)

describe('my appointments tabs', () => {
  it('separates the active appointments that have not ended from the rest', async () => {
    await renderPage([
      appointment(120, 'PENDING'),
      appointment(60, 'CANCELLED'),
      appointment(-5, 'CONFIRMED'), // in progress
      appointment(-60, 'CONFIRMED'), // ended without an attendance result
      appointment(-120, 'ATTENDED'),
      appointment(-180, 'NO_SHOW'),
    ])

    expect(screen.getByRole('tab', { name: 'Próximas' }).getAttribute('aria-selected')).toBe('true')
    expect(screen.getByRole('tabpanel', { name: 'Próximas' })).toBeTruthy()
    expect(statuses()).toEqual(['Pendiente', 'Confirmada'])

    fireEvent.click(screen.getByRole('tab', { name: 'Historial' }))

    expect(screen.getByRole('tabpanel', { name: 'Historial' })).toBeTruthy()
    expect(statuses()).toEqual(['Cancelada', 'Confirmada', 'Atendida', 'Ausente'])
    expect(apiClient.getMyAppointments).toHaveBeenCalledTimes(1)
  })

  it('explains that there are no upcoming appointments', async () => {
    await renderPage([appointment(-60, 'ATTENDED')])

    expect(screen.getByText('No tienes citas próximas.')).toBeTruthy()
    expect(screen.queryByRole('list')).toBeNull()
  })

  it('explains that the history is empty', async () => {
    await renderPage([appointment(60, 'CONFIRMED')])
    fireEvent.click(screen.getByRole('tab', { name: 'Historial' }))

    expect(screen.getByText('Todavía no tienes citas en el historial.')).toBeTruthy()
    expect(screen.queryByRole('list')).toBeNull()
  })

  it('explains that another page may have the upcoming appointments', async () => {
    const all = [
      ...[120, 60].map((minutes) => appointment(minutes, 'CONFIRMED')),
      ...Array.from({ length: 11 }, (_, index) => appointment(-60 * (index + 1), 'ATTENDED')),
    ]
    await renderPages(all)
    expect(statuses()).toEqual(['Confirmada', 'Confirmada'])

    fireEvent.click(screen.getByRole('button', { name: 'Ir a la página 2' }))

    expect(await screen.findByText('No hay citas de esta pestaña en esta página.')).toBeTruthy()
    expect(screen.queryByText('No tienes citas próximas.')).toBeNull()
  })

  it('explains that another page may have the history', async () => {
    const all = [
      ...Array.from({ length: 10 }, (_, index) => appointment(60 * (10 - index), 'CONFIRMED')),
      ...[-60, -120, -180].map((minutes) => appointment(minutes, 'ATTENDED')),
    ]
    await renderPages(all)
    fireEvent.click(screen.getByRole('tab', { name: 'Historial' }))

    expect(screen.getByText('No hay citas de esta pestaña en esta página.')).toBeTruthy()
    expect(screen.queryByText('Todavía no tienes citas en el historial.')).toBeNull()

    fireEvent.click(screen.getByRole('button', { name: 'Ir a la página 2' }))

    await screen.findAllByText('Atendida')
    expect(statuses()).toEqual(['Atendida', 'Atendida', 'Atendida'])
  })

  it('moves between the tabs with the arrow keys and leaves only the selected one in the tab order', async () => {
    await renderPage([appointment(60, 'CONFIRMED')])
    const upcoming = screen.getByRole('tab', { name: 'Próximas' })
    const history = screen.getByRole('tab', { name: 'Historial' })
    expect([upcoming.tabIndex, history.tabIndex]).toEqual([0, -1])

    upcoming.focus()
    fireEvent.keyDown(upcoming, { key: 'ArrowRight' })

    expect(document.activeElement).toBe(history)
  })

  it('keeps the pages in both tabs', async () => {
    await renderPage([appointment(60, 'CONFIRMED')], 12)
    expect(screen.getByRole('navigation', { name: 'Páginas de citas' })).toBeTruthy()

    fireEvent.click(screen.getByRole('tab', { name: 'Historial' }))

    expect(screen.getByRole('navigation', { name: 'Páginas de citas' })).toBeTruthy()
  })
})

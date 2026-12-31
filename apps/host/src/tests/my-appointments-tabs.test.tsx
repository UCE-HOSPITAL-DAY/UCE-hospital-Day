import { cleanup, fireEvent, render, screen } from '@testing-library/react'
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
  render(
    <ThemeProvider theme={theme}>
      <MyAppointmentsPage />
    </ThemeProvider>,
  )
  await screen.findByRole('tablist', { name: 'Tus citas' })
}

function statuses() {
  return screen.getAllByRole('listitem').map((item) => item.querySelector('.MuiChip-label')?.textContent)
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

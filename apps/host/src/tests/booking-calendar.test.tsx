import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { AvailabilitySlot } from '@uce/shared'
import BookingCalendar from '../components/booking/BookingCalendar'
import type { AvailabilityState } from '../hooks/useProfessionalAvailability'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({ getClosedDayNotices: vi.fn() }))

vi.mock('../api/client', () => ({ apiClient }))

// Guayaquil is UTC-5: both slots are on Thursday 31 December 2026, at 09:00 and 09:15.
const first: AvailabilitySlot = { start: '2026-12-31T14:00:00Z', end: '2026-12-31T14:15:00Z' }
const second: AvailabilitySlot = { start: '2026-12-31T14:15:00Z', end: '2026-12-31T14:30:00Z' }
const withSlots: AvailabilityState = {
  status: 'success',
  availability: { professionalId: 'pro-1', timeZone: 'America/Guayaquil', slots: [first, second] },
}

function renderCalendar(state: AvailabilityState, onChange = vi.fn()) {
  render(
    <ThemeProvider theme={theme}>
      <BookingCalendar state={state} value={null} onChange={onChange} onRetry={vi.fn()} />
    </ThemeProvider>,
  )
  return onChange
}

beforeEach(() => {
  apiClient.getClosedDayNotices.mockReset().mockResolvedValue([{ date: '2026-12-25', description: 'Navidad' }])
})
afterEach(cleanup)

describe('booking calendar', () => {
  it('opens on the month of the free slots and shows why each day can or cannot be booked', async () => {
    renderCalendar(withSlots)

    expect(screen.getByText('diciembre de 2026')).toBeTruthy()
    expect(await screen.findByText('Sin atención (Navidad)')).toBeTruthy()
    expect(apiClient.getClosedDayNotices).toHaveBeenCalledWith('2026-12-01', '2026-12-31')
    const available = screen.getAllByRole('button', { name: /Citas disponibles/ })
    expect(available).toHaveLength(1)
    expect(available[0].getAttribute('aria-label')).toBe('jueves, 31 de diciembre: Citas disponibles 2')
    // December 2026 has 4 Saturdays and 4 Sundays.
    expect(screen.getAllByText('Cerrado')).toHaveLength(8)
    // Its 23 weekdays minus the closed day and the day with slots, plus the legend.
    expect(screen.getAllByText('No disponible')).toHaveLength(22)
  })

  it('opens the free slots of the day and reports the chosen one', async () => {
    const onChange = renderCalendar(withSlots)

    fireEvent.click(await screen.findByRole('button', { name: /Citas disponibles/ }))
    const dialog = screen.getByRole('dialog', { name: 'Citas disponibles' })
    expect(within(dialog).getByText('jueves, 31 de diciembre de 2026')).toBeTruthy()
    fireEvent.click(within(dialog).getByLabelText('09:15'))

    expect(onChange).toHaveBeenCalledWith(second)
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
  })

  it('opens nothing for a day without free slots', async () => {
    renderCalendar(withSlots)

    fireEvent.click(await screen.findByText('Sin atención (Navidad)'))

    expect(screen.queryByRole('dialog')).toBeNull()
  })

  it('moves to the next month and asks for its closed days', async () => {
    renderCalendar(withSlots)

    fireEvent.click(screen.getByRole('button', { name: 'Mes siguiente' }))

    expect(screen.getByText('enero de 2027')).toBeTruthy()
    await waitFor(() => expect(apiClient.getClosedDayNotices).toHaveBeenCalledWith('2027-01-01', '2027-01-31'))
    expect(screen.queryByRole('button', { name: /Citas disponibles/ })).toBeNull()
  })

  it('asks for a professional before showing the calendar', () => {
    renderCalendar({ status: 'idle' })

    expect(screen.getByText('Elige primero un profesional para ver sus horarios.')).toBeTruthy()
  })
})

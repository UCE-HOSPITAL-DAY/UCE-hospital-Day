import { act, cleanup, render, screen } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { AppointmentStatus, AppointmentSummary } from '@uce/shared'
import AppointmentHistoryList from '../components/appointments/AppointmentHistoryList'
import { useNow } from '../hooks/useNow'
import { theme } from '../styles/theme'

vi.mock('../api/client', () => ({ apiClient: {} }))

const now = new Date('2027-03-01T12:00:00Z')
const lateMessage = 'Ya no puedes cancelar ni reprogramar: faltan menos de 30 minutos para el inicio.'
const deadlineNote = 'Puedes cancelar o reprogramar hasta 30 minutos antes.'

function AppointmentList({ appointment }: { appointment: AppointmentSummary }) {
  return (
    <AppointmentHistoryList
      appointments={[appointment]}
      timeZone="America/Guayaquil"
      now={useNow()}
      onCancelled={() => {}}
      onRescheduled={() => {}}
    />
  )
}

function renderAppointment(minutesToStart: number, status: AppointmentStatus = 'CONFIRMED') {
  const start = now.getTime() + minutesToStart * 60_000
  const appointment: AppointmentSummary = {
    appointmentId: 'appt-1',
    professionalId: 'pro-1',
    careUnitId: 'unit-1',
    start: new Date(start).toISOString(),
    end: new Date(start + 15 * 60_000).toISOString(),
    status,
    billingMode: 'FREE_STUDENT',
  }
  render(
    <ThemeProvider theme={theme}>
      <AppointmentList appointment={appointment} />
    </ThemeProvider>,
  )
}

function expectButtons({ disabled, text }: { disabled: boolean; text: string }) {
  for (const name of ['Cancelar cita', 'Reprogramar cita']) {
    const button = screen.getByRole('button', { name })
    expect(button.hasAttribute('disabled')).toBe(disabled)
    const description = document.getElementById(button.getAttribute('aria-describedby') ?? '')
    expect(description?.textContent).toBe(text)
  }
}

beforeEach(() => {
  vi.useFakeTimers()
  vi.setSystemTime(now)
})
afterEach(() => {
  cleanup()
  vi.useRealTimers()
})

describe('appointment actions', () => {
  it('disables both buttons and explains why 29 minutes before the start', () => {
    renderAppointment(29)

    expectButtons({ disabled: true, text: lateMessage })
    expect(screen.queryByText(deadlineNote)).toBeNull()
  })

  it('keeps both buttons active at exactly 30 minutes, with the deadline note', () => {
    renderAppointment(30)

    expectButtons({ disabled: false, text: deadlineNote })
    expect(screen.queryByText(lateMessage)).toBeNull()
  })

  it.each([
    [29, true, 'Ya no puedes cancelar: faltan menos de 30 minutos para el inicio.'],
    [30, false, 'Puedes cancelar hasta 30 minutos antes.'],
  ])('mentions only cancelling for a pending appointment %i minutes before the start', (minutes, disabled, text) => {
    renderAppointment(minutes, 'PENDING')

    const button = screen.getByRole('button', { name: 'Cancelar cita' })
    expect(button.hasAttribute('disabled')).toBe(disabled)
    expect(document.getElementById(button.getAttribute('aria-describedby') ?? '')?.textContent).toBe(text)
    expect(screen.queryByRole('button', { name: 'Reprogramar cita' })).toBeNull()
    expect(screen.queryByText(/reprogramar/)).toBeNull()
  })

  it('disables the buttons when the deadline passes while the page is open', () => {
    renderAppointment(30)

    act(() => vi.advanceTimersByTime(1_000))

    expectButtons({ disabled: true, text: lateMessage })
  })

  it.each([
    ['has started', 0, 'CONFIRMED'],
    ['was cancelled', 120, 'CANCELLED'],
  ] as const)('shows no buttons or deadline text when the appointment %s', (_case, minutes, status) => {
    renderAppointment(minutes, status)

    expect(screen.queryByRole('button')).toBeNull()
    expect(screen.queryByText(lateMessage)).toBeNull()
    expect(screen.queryByText(deadlineNote)).toBeNull()
  })
})

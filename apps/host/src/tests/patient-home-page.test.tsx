import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { AppointmentHistory, AppointmentSummary } from '@uce/shared'
import PatientHomePage from '../pages/PatientHomePage'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({
  getMyAppointments: vi.fn(),
  getCareUnits: vi.fn(),
  getProfessionals: vi.fn(),
}))

vi.mock('../api/client', () => ({ apiClient }))
vi.mock('../hooks/useSession', () => ({ useSession: () => ({ user: { fullName: 'Sofía Andrade' } }) }))

function appointment(overrides: Partial<AppointmentSummary>): AppointmentSummary {
  return {
    appointmentId: 'appt-1',
    professionalId: 'pro-1',
    careUnitId: 'unit-1',
    start: '2099-03-01T14:00:00Z',
    end: '2099-03-01T14:15:00Z',
    status: 'CONFIRMED',
    billingMode: 'FREE_STUDENT',
    ...overrides,
  }
}

function history(items: AppointmentSummary[]): AppointmentHistory {
  return { items, page: 0, size: 10, totalItems: items.length }
}

function renderPage() {
  render(
    <ThemeProvider theme={theme}>
      <MemoryRouter>
        <PatientHomePage />
      </MemoryRouter>
    </ThemeProvider>,
  )
}

beforeEach(() => {
  apiClient.getMyAppointments.mockReset()
  apiClient.getMyAppointments.mockResolvedValue(history([]))
  apiClient.getCareUnits.mockResolvedValue([])
  apiClient.getProfessionals.mockResolvedValue([])
})
afterEach(cleanup)

describe('patient home page', () => {
  it('greets the patient and shows the notices and shortcuts', async () => {
    renderPage()

    expect(screen.getByRole('heading', { level: 1 }).textContent).toBe('Hola, Sofía Andrade')
    expect(screen.getByText('Agenda tu cita en menos de 2 minutos')).toBeTruthy()
    expect(screen.getByText('Gratis para estudiantes activos')).toBeTruthy()
    expect(screen.getByText('Hasta 2 citas activas')).toBeTruthy()
    expect(screen.getByRole('link', { name: 'Mis citas' }).getAttribute('href')).toBe('/appointments')
    expect(screen.getByText('Próximamente')).toBeTruthy()
    expect(await screen.findByText(/No tienes citas próximas/)).toBeTruthy()
  })

  it('shows the next active appointment and how many active appointments the patient has', async () => {
    apiClient.getMyAppointments.mockResolvedValue(
      history([
        appointment({ appointmentId: 'a' }),
        appointment({ appointmentId: 'b', status: 'CANCELLED' }),
      ]),
    )
    renderPage()

    expect(await screen.findByRole('region', { name: 'Próxima cita' })).toBeTruthy()
    expect(screen.getByText('09:00 – 09:15')).toBeTruthy()
    expect(screen.getByText('1 de 2')).toBeTruthy()
    expect(apiClient.getMyAppointments).toHaveBeenCalledWith(0, 10)
  })

  it('shows an empty quota when there are no appointments', async () => {
    renderPage()

    expect(await screen.findByText('0 de 2')).toBeTruthy()
  })

  it('offers to retry when the appointments cannot be loaded', async () => {
    apiClient.getMyAppointments.mockRejectedValueOnce(new Error('network'))
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByText('0 de 2')).toBeTruthy()
    expect(apiClient.getMyAppointments).toHaveBeenCalledTimes(2)
  })
})
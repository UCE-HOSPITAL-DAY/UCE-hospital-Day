import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError, UnauthorizedError } from '@uce/shared'
import type { AppointmentHistory, AppointmentSummary } from '@uce/shared'
import MyAppointmentsPage from '../pages/MyAppointmentsPage'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({ getMyAppointments: vi.fn(), cancelAppointment: vi.fn() }))

vi.mock('../api/client', () => ({ apiClient }))

function appointment(overrides: Partial<AppointmentSummary>): AppointmentSummary {
  return {
    appointmentId: 'appt-1',
    professionalId: 'pro-1',
    careUnitId: 'unit-1',
    // Monday 1 March 2027, 09:00–09:15 in Guayaquil.
    start: '2027-03-01T14:00:00Z',
    end: '2027-03-01T14:15:00Z',
    status: 'CONFIRMED',
    billingMode: 'FREE_STUDENT',
    ...overrides,
  }
}

function history(items: AppointmentSummary[], page = 0, totalItems = items.length): AppointmentHistory {
  return { items, page, size: 10, totalItems }
}

function renderPage() {
  render(
    <ThemeProvider theme={theme}>
      <MyAppointmentsPage />
    </ThemeProvider>,
  )
}

beforeEach(() => {
  apiClient.getMyAppointments.mockReset()
  apiClient.cancelAppointment.mockReset()
})
afterEach(cleanup)

describe('my appointments page', () => {
  it('shows each stored appointment in Guayaquil time with its status and billing', async () => {
    apiClient.getMyAppointments.mockResolvedValue(
      history([
        appointment({ appointmentId: 'a', status: 'CONFIRMED' }),
        appointment({
          appointmentId: 'b',
          start: '2027-02-26T15:30:00Z',
          end: '2027-02-26T15:45:00Z',
          status: 'CANCELLED',
          billingMode: 'SANDBOX_PAYMENT_REQUIRED',
          cancellationReason: 'PAYMENT_EXPIRED',
        }),
      ]),
    )
    renderPage()

    expect(screen.getByRole('status').textContent).toContain('Cargando tus citas')
    const [first, second] = within(await screen.findByRole('list')).getAllByRole('listitem')
    expect(first.textContent).toContain('lunes, 1 de marzo de 2027')
    expect(first.textContent).toContain('09:00 – 09:15')
    expect(within(first).getByText('Confirmada')).toBeTruthy()
    expect(first.textContent).toContain('Sin costo · estudiante UCE')
    expect(second.textContent).toContain('10:30 – 10:45')
    expect(within(second).getByText('Cancelada')).toBeTruthy()
    expect(second.textContent).toContain('Pago en línea')
    expect(second.textContent).toContain('el pago no se completó a tiempo')
    expect(apiClient.getMyAppointments).toHaveBeenCalledWith(0, 10)
  })

    it('offers to cancel only the active appointments that have not started', async () => {
    apiClient.getMyAppointments.mockResolvedValue(
      history([
        appointment({ appointmentId: 'a', start: '2099-03-01T14:00:00Z', end: '2099-03-01T14:15:00Z' }),
        appointment({
          appointmentId: 'b',
          start: '2099-03-02T14:00:00Z',
          end: '2099-03-02T14:15:00Z',
          status: 'CANCELLED',
        }),
        appointment({
          appointmentId: 'c',
          start: '2020-03-01T14:00:00Z',
          end: '2020-03-01T14:15:00Z',
          status: 'ATTENDED',
        }),
      ]),
    )
    renderPage()

    const items = within(await screen.findByRole('list')).getAllByRole('listitem')
    expect(within(items[0]).getByRole('button', { name: 'Cancelar cita' })).toBeTruthy()
    expect(within(items[1]).queryByRole('button')).toBeNull()
    expect(within(items[2]).queryByRole('button')).toBeNull()
    expect(screen.queryByRole('button', { name: /reprogramar/i })).toBeNull()
  })

  it('cancels an appointment and loads the list again from the server', async () => {
    const future = appointment({ start: '2099-03-01T14:00:00Z', end: '2099-03-01T14:15:00Z' })
    apiClient.getMyAppointments
      .mockResolvedValueOnce(history([future]))
      .mockResolvedValueOnce(history([{ ...future, status: 'CANCELLED' }]))
    apiClient.cancelAppointment.mockResolvedValue(undefined)
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: 'Cancelar cita' }))
    fireEvent.click(screen.getByRole('button', { name: 'Sí, cancelar cita' }))

    expect(await screen.findByText('Cancelada')).toBeTruthy()
    expect(apiClient.cancelAppointment).toHaveBeenCalledWith('appt-1')
    expect(apiClient.getMyAppointments).toHaveBeenCalledTimes(2)
    expect(screen.queryByRole('button', { name: 'Cancelar cita' })).toBeNull()
  })
  
  it('explains that there are no appointments yet', async () => {
    apiClient.getMyAppointments.mockResolvedValue(history([]))
    renderPage()

    expect(await screen.findByText('Todavía no tienes citas.')).toBeTruthy()
    expect(screen.queryByRole('navigation', { name: 'Páginas de citas' })).toBeNull()
  })

  it('asks the next page from the server when the patient changes the page', async () => {
    const january = appointment({ appointmentId: 'k', start: '2027-01-04T13:00:00Z', end: '2027-01-04T13:15:00Z' })
    apiClient.getMyAppointments
      .mockResolvedValueOnce(history([appointment({ appointmentId: 'a' })], 0, 12))
      .mockResolvedValueOnce(history([january], 1, 12))
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: 'Ir a la página 2' }))

    expect(await screen.findByText('lunes, 4 de enero de 2027')).toBeTruthy()
    expect(apiClient.getMyAppointments).toHaveBeenLastCalledWith(1, 10)
    expect(screen.getByRole('button', { name: 'Página 2, actual' })).toBeTruthy()
  })

   it('keeps the page buttons while a page loads and after it fails', async () => {
    let failPage: (error: Error) => void = () => {}
    apiClient.getMyAppointments
      .mockResolvedValueOnce(history([appointment({})], 0, 12))
      .mockReturnValueOnce(
        new Promise((_resolve, reject) => {
          failPage = reject
        }),
      )
      .mockResolvedValueOnce(history([appointment({})], 0, 12))
    renderPage()

    const secondPage = await screen.findByRole('button', { name: 'Ir a la página 2' })
    secondPage.focus()
    fireEvent.click(secondPage)

    expect(screen.getByRole('status').textContent).toContain('Cargando tus citas')
    expect(document.activeElement).toBe(screen.getByRole('button', { name: 'Página 2, actual' }))

    failPage(new ApiRequestError(500, 'Internal Server Error'))
    expect(await screen.findByRole('alert')).toBeTruthy()
    fireEvent.click(screen.getByRole('button', { name: 'Ir a la página 1' }))

    expect(await screen.findByText('lunes, 1 de marzo de 2027')).toBeTruthy()
    expect(apiClient.getMyAppointments).toHaveBeenLastCalledWith(0, 10)
  })

  it.each([
    [new UnauthorizedError(null), 'Tu sesión expiró. Vuelve a iniciar sesión.'],
    [new ApiRequestError(403, 'Forbidden'), 'Necesitas el rol de paciente para ver tus citas.'],
  ])('explains a failed request and loads it again on retry (%s)', async (error, message) => {
    apiClient.getMyAppointments.mockRejectedValueOnce(error).mockResolvedValueOnce(history([appointment({})]))
    renderPage()

    expect(await screen.findByText(message)).toBeTruthy()
    fireEvent.click(screen.getByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByRole('list')).toBeTruthy()
    expect(apiClient.getMyAppointments).toHaveBeenCalledTimes(2)
  })
})
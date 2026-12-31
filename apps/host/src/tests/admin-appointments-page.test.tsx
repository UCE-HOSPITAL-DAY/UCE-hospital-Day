import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError } from '@uce/shared'
import type { AdminAppointment, AdminAppointmentPage, AppointmentSummary } from '@uce/shared'
import AdminAppointmentsPage from '../pages/AdminAppointmentsPage'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({
  getAdminAppointments: vi.fn(),
  getAdminCareUnits: vi.fn(),
  getAdminProfessionals: vi.fn(),
  cancelAppointmentAsAdmin: vi.fn(),
}))

vi.mock('../api/client', () => ({ apiClient }))

function itemOf(overrides: Partial<AppointmentSummary> = {}, patientName?: string): AdminAppointment {
  return {
    appointment: {
      appointmentId: 'appointment-1',
      professionalId: 'professional-1',
      careUnitId: 'unit-1',
      start: '2027-03-01T14:00:00Z',
      end: '2027-03-01T14:15:00Z',
      status: 'CONFIRMED',
      billingMode: 'FREE_STUDENT',
      ...overrides,
    },
    patientId: 'patient-1',
    patientName,
    patientEmail: patientName ? 'ana@uce.edu.ec' : undefined,
  }
}

function pageOf(items: AdminAppointment[], totalItems = items.length): AdminAppointmentPage {
  return { items, page: 0, size: 10, totalItems }
}

function renderPage() {
  render(
    <ThemeProvider theme={theme}>
      <AdminAppointmentsPage />
    </ThemeProvider>,
  )
}

beforeEach(() => {
  apiClient.getAdminAppointments.mockReset()
  apiClient.cancelAppointmentAsAdmin.mockReset()
  apiClient.getAdminCareUnits.mockReset().mockResolvedValue({
    items: [{ id: 'unit-1', name: 'Medicina General', description: '', type: 'MEDICAL', active: true }],
    page: 0,
    size: 50,
    totalItems: 1,
  })
  apiClient.getAdminProfessionals.mockReset().mockResolvedValue({
    items: [{ id: 'professional-1', userId: 'user-1', careUnitId: 'unit-1', displayName: 'Dra. Ana Ruiz', active: true }],
    page: 0,
    size: 50,
    totalItems: 1,
  })
})
afterEach(cleanup)

describe('administrator appointments page', () => {
  it('shows each appointment with its patient, names and status, and offers to cancel only active ones', async () => {
    apiClient.getAdminAppointments.mockResolvedValue(
      pageOf([
        itemOf({}, 'Ana Pérez'),
        itemOf({ appointmentId: 'appointment-2', status: 'ATTENDED' }),
      ]),
    )
    renderPage()

    expect(screen.getByRole('status').textContent).toContain('Cargando citas')
    const [, first, second] = within(await screen.findByRole('table', { name: 'Citas' })).getAllByRole('row')
    expect(first.textContent).toContain('lunes, 1 de marzo de 2027')
    expect(first.textContent).toContain('09:00 – 09:15')
    expect(first.textContent).toContain('Ana Pérez')
    expect(first.textContent).toContain('ana@uce.edu.ec')
    expect(first.textContent).toContain('Medicina General')
    expect(first.textContent).toContain('Dra. Ana Ruiz')
    expect(within(first).getByRole('button', { name: 'Cancelar cita de Ana Pérez' })).toBeTruthy()
    expect(second.textContent).toContain('Sin perfil')
    expect(within(second).getByText('Atendida')).toBeTruthy()
    expect(within(second).queryByRole('button')).toBeNull()
    expect(apiClient.getAdminAppointments).toHaveBeenCalledWith({}, 0, 10)
  })

  it('requests the appointments again with each filter', async () => {
    apiClient.getAdminAppointments.mockResolvedValue(pageOf([]))
    renderPage()
    expect(await screen.findByText('No hay citas con estos filtros.')).toBeTruthy()

    fireEvent.change(screen.getByLabelText('Servicio'), { target: { value: 'unit-1' } })
    fireEvent.change(screen.getByLabelText('Profesional'), { target: { value: 'professional-1' } })
    fireEvent.change(screen.getByLabelText('Fecha'), { target: { value: '2027-03-01' } })
    fireEvent.change(screen.getByLabelText('Estado'), { target: { value: 'CONFIRMED' } })

    await waitFor(() =>
      expect(apiClient.getAdminAppointments).toHaveBeenLastCalledWith(
        { careUnitId: 'unit-1', professionalId: 'professional-1', date: '2027-03-01', status: 'CONFIRMED' },
        0,
        10,
      ),
    )
  })

  it('cancels an appointment with the written reason and loads the list again', async () => {
    apiClient.getAdminAppointments
      .mockResolvedValueOnce(pageOf([itemOf({}, 'Ana Pérez')]))
      .mockResolvedValueOnce(pageOf([itemOf({ status: 'CANCELLED' }, 'Ana Pérez')]))
    apiClient.cancelAppointmentAsAdmin.mockResolvedValue(undefined)
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: 'Cancelar cita de Ana Pérez' }))
    const dialog = screen.getByRole('dialog')
    const confirm = within(dialog).getByRole('button', { name: 'Cancelar cita' })
    expect((confirm as HTMLButtonElement).disabled).toBe(true)
    fireEvent.change(within(dialog).getByLabelText(/Motivo/), { target: { value: '  El médico no llegó ' } })
    fireEvent.click(confirm)

    // MUI closes the dialog with a transition; under a loaded CI runner it can take over a second.
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull(), { timeout: 3000 })
    expect(apiClient.cancelAppointmentAsAdmin).toHaveBeenCalledWith('appointment-1', 'El médico no llegó')
    expect(await screen.findByText('Cancelada', {}, { timeout: 3000 })).toBeTruthy()
  })

  it('keeps the dialog open and explains why the cancellation failed', async () => {
    apiClient.getAdminAppointments.mockResolvedValue(pageOf([itemOf({}, 'Ana Pérez')]))
    apiClient.cancelAppointmentAsAdmin.mockRejectedValue(
      new ApiRequestError(409, 'not active', {
        status: 409,
        code: 'APPOINTMENT_NOT_ACTIVE',
        message: 'not active',
        timestamp: '2026-12-30T12:00:00Z',
        path: '/api/v1/appointments/appointment-1/cancel',
      }),
    )
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: 'Cancelar cita de Ana Pérez' }))
    const dialog = screen.getByRole('dialog')
    fireEvent.change(within(dialog).getByLabelText(/Motivo/), { target: { value: 'El médico no llegó' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Cancelar cita' }))

    expect((await within(dialog).findByRole('alert')).textContent).toContain('La cita ya no está activa')
  })
})

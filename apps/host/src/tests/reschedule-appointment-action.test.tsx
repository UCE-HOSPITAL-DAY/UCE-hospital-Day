import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError } from '@uce/shared'
import type { AppointmentSummary, ProfessionalAvailability } from '@uce/shared'
import RescheduleAppointmentAction from '../components/appointments/RescheduleAppointmentAction'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({
  getProfessionalAvailability: vi.fn(),
  rescheduleAppointment: vi.fn(),
}))

vi.mock('../api/client', () => ({ apiClient }))

const appointment: AppointmentSummary = {
  appointmentId: 'appointment-1',
  professionalId: 'pro-1',
  careUnitId: 'unit-1',
  start: '2027-03-01T14:00:00Z',
  end: '2027-03-01T14:15:00Z',
  status: 'CONFIRMED',
  billingMode: 'FREE_STUDENT',
}

// Guayaquil is UTC-5: 15:00Z is 10:00 and 15:15Z is 10:15.
const freeSlots: ProfessionalAvailability = {
  professionalId: 'pro-1',
  timeZone: 'America/Guayaquil',
  slots: [
    { start: '2027-03-01T15:00:00Z', end: '2027-03-01T15:15:00Z' },
    { start: '2027-03-01T15:15:00Z', end: '2027-03-01T15:30:00Z' },
  ],
}

const onRescheduled = vi.fn()

function openRescheduling() {
  render(
    <ThemeProvider theme={theme}>
      <RescheduleAppointmentAction appointment={appointment} onRescheduled={onRescheduled} />
    </ThemeProvider>,
  )
  fireEvent.click(screen.getByRole('button', { name: 'Reprogramar cita' }))
}

function rejected(status: number, code: string) {
  return new ApiRequestError(status, 'Rejected', { status, code, message: 'Rejected' })
}

beforeEach(() => {
  apiClient.getProfessionalAvailability.mockReset()
  apiClient.getProfessionalAvailability.mockResolvedValue(freeSlots)
  apiClient.rescheduleAppointment.mockReset()
  onRescheduled.mockReset()
})
afterEach(cleanup)

describe('reschedule appointment action', () => {
  it('shows the current time and the free slots of the same professional', async () => {
    openRescheduling()

    const dialog = screen.getByRole('dialog', { name: 'Reprogramar cita' })
    expect(dialog.textContent).toContain('lunes, 1 de marzo de 2027')
    expect(dialog.textContent).toContain('09:00 – 09:15')
    expect(await screen.findByLabelText('10:00')).toBeTruthy()
    expect(apiClient.getProfessionalAvailability).toHaveBeenCalledWith('pro-1')
    expect(screen.getByRole('button', { name: 'Confirmar nuevo horario' }).hasAttribute('disabled')).toBe(true)
    expect(apiClient.rescheduleAppointment).not.toHaveBeenCalled()
  })

  it('shows the new time and sends the new start once it is confirmed', async () => {
    apiClient.rescheduleAppointment.mockResolvedValue(undefined)
    openRescheduling()

    fireEvent.click(await screen.findByLabelText('10:00'))
    expect(screen.getByRole('dialog').textContent).toContain('Nuevo horario: lunes, 1 de marzo de 2027, de 10:00 – 10:15')
    fireEvent.click(screen.getByRole('button', { name: 'Confirmar nuevo horario' }))

    await waitFor(() => expect(onRescheduled).toHaveBeenCalledTimes(1))
    expect(apiClient.rescheduleAppointment).toHaveBeenCalledWith('appointment-1', '2027-03-01T15:00:00Z')
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
  })

  it('keeps the current time when the patient chooses to keep it', async () => {
    openRescheduling()
    fireEvent.click(await screen.findByLabelText('10:00'))

    fireEvent.click(screen.getByRole('button', { name: 'Mantener horario actual' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    expect(apiClient.rescheduleAppointment).not.toHaveBeenCalled()
    expect(onRescheduled).not.toHaveBeenCalled()
  })

  it('sends the change once and blocks a second click while sending', async () => {
    let finish: () => void = () => {}
    apiClient.rescheduleAppointment.mockReturnValue(
      new Promise<void>((resolve) => {
        finish = resolve
      }),
    )
    openRescheduling()
    fireEvent.click(await screen.findByLabelText('10:00'))

    fireEvent.click(screen.getByRole('button', { name: 'Confirmar nuevo horario' }))
    const sending = screen.getByRole('button', { name: 'Reprogramando…' })
    expect(sending.hasAttribute('disabled')).toBe(true)
    expect(screen.getByRole('button', { name: 'Mantener horario actual' }).hasAttribute('disabled')).toBe(true)
    fireEvent.click(sending)

    expect(apiClient.rescheduleAppointment).toHaveBeenCalledTimes(1)
    expect(onRescheduled).not.toHaveBeenCalled()

    finish()
    await waitFor(() => expect(onRescheduled).toHaveBeenCalledTimes(1))
  })

  it('explains a rejection inside the dialog and does not report a change', async () => {
    apiClient.rescheduleAppointment.mockRejectedValue(rejected(422, 'RESCHEDULE_DEADLINE_PASSED'))
    openRescheduling()
    fireEvent.click(await screen.findByLabelText('10:00'))

    fireEvent.click(screen.getByRole('button', { name: 'Confirmar nuevo horario' }))

    expect(await screen.findByText(/Ya no puedes reprogramar esta cita/)).toBeTruthy()
    expect(screen.getByRole('dialog').textContent).toContain('Cita actual: lunes, 1 de marzo de 2027')
    expect(onRescheduled).not.toHaveBeenCalled()
    expect(apiClient.getProfessionalAvailability).toHaveBeenCalledTimes(1)
  })

  it('clears the choice and loads the slots again when the chosen one was taken', async () => {
    apiClient.rescheduleAppointment.mockRejectedValue(rejected(409, 'SLOT_UNAVAILABLE'))
    openRescheduling()
    fireEvent.click(await screen.findByLabelText('10:00'))

    fireEvent.click(screen.getByRole('button', { name: 'Confirmar nuevo horario' }))

    expect(await screen.findByText(/Ese horario ya no está disponible/)).toBeTruthy()
    await waitFor(() => expect(apiClient.getProfessionalAvailability).toHaveBeenCalledTimes(2))
    expect(screen.queryByText(/Nuevo horario:/)).toBeNull()
    expect(await screen.findByLabelText('10:15')).toBeTruthy()
    expect(screen.getByRole('button', { name: 'Confirmar nuevo horario' }).hasAttribute('disabled')).toBe(true)
    expect(onRescheduled).not.toHaveBeenCalled()
  })
})

import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError } from '@uce/shared'
import type { AppointmentSummary } from '@uce/shared'
import CancelAppointmentAction from '../components/appointments/CancelAppointmentAction'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({ cancelAppointment: vi.fn() }))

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

const onCancelled = vi.fn()

function openConfirmation() {
  render(
    <ThemeProvider theme={theme}>
      <CancelAppointmentAction appointment={appointment} onCancelled={onCancelled} />
    </ThemeProvider>,
  )
  fireEvent.click(screen.getByRole('button', { name: 'Cancelar cita' }))
}

beforeEach(() => {
  apiClient.cancelAppointment.mockReset()
  onCancelled.mockReset()
})
afterEach(cleanup)

describe('cancel appointment action', () => {
  it('asks for confirmation with the day and time before sending anything', () => {
    openConfirmation()

    const dialog = screen.getByRole('dialog', { name: '¿Cancelar esta cita?' })
    expect(dialog.textContent).toContain('lunes, 1 de marzo de 2027')
    expect(dialog.textContent).toContain('09:00 – 09:15')
    expect(apiClient.cancelAppointment).not.toHaveBeenCalled()
  })

  it('keeps the appointment when the patient chooses to keep it', async () => {
    openConfirmation()

    fireEvent.click(screen.getByRole('button', { name: 'Mantener cita' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    expect(apiClient.cancelAppointment).not.toHaveBeenCalled()
    expect(onCancelled).not.toHaveBeenCalled()
  })

  it('sends the cancellation once, blocks a second click while sending and then refreshes', async () => {
    let finish: () => void = () => {}
    apiClient.cancelAppointment.mockReturnValue(
      new Promise<void>((resolve) => {
        finish = resolve
      }),
    )
    openConfirmation()

    fireEvent.click(screen.getByRole('button', { name: 'Sí, cancelar cita' }))
    const sending = screen.getByRole('button', { name: 'Cancelando…' })
    expect(sending.hasAttribute('disabled')).toBe(true)
    expect(screen.getByRole('button', { name: 'Mantener cita' }).hasAttribute('disabled')).toBe(true)
    fireEvent.click(sending)

    expect(apiClient.cancelAppointment).toHaveBeenCalledTimes(1)
    expect(apiClient.cancelAppointment).toHaveBeenCalledWith('appointment-1')
    expect(onCancelled).not.toHaveBeenCalled()

    finish()
    await waitFor(() => expect(onCancelled).toHaveBeenCalledTimes(1))
  })

  it('explains a rejection inside the confirmation and does not report a cancellation', async () => {
    apiClient.cancelAppointment.mockRejectedValue(
      new ApiRequestError(422, 'Late', { status: 422, code: 'CANCELLATION_DEADLINE_PASSED', message: 'Late' }),
    )
    openConfirmation()

    fireEvent.click(screen.getByRole('button', { name: 'Sí, cancelar cita' }))

    expect((await screen.findByRole('alert')).textContent).toContain('Ya no puedes cancelar esta cita')
    expect(screen.getByRole('dialog')).toBeTruthy()
    expect(onCancelled).not.toHaveBeenCalled()
    await waitFor(() =>
      expect(screen.getByRole('button', { name: 'Sí, cancelar cita' }).hasAttribute('disabled')).toBe(false),
    )
  })
})

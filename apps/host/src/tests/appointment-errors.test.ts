import { describe, expect, it } from 'vitest'
import { ApiRequestError, NetworkError, UnauthorizedError } from '@uce/shared'
import { describeCancellationError } from '../components/appointments/appointment-errors'

function rejected(status: number, code: string) {
  return new ApiRequestError(status, 'Rejected', { status, code, message: 'Rejected' })
}

describe('cancellation errors', () => {
  it.each([
    {
      name: 'a deadline that has passed',
      error: rejected(422, 'CANCELLATION_DEADLINE_PASSED'),
      message: 'Ya no puedes cancelar esta cita: solo se puede hasta 30 minutos antes del inicio.',
    },
    {
      name: 'an appointment that is no longer active',
      error: rejected(409, 'APPOINTMENT_NOT_ACTIVE'),
      message: 'Esta cita ya no está activa, así que no se puede cancelar.',
    },
    {
      name: 'an appointment that is not found',
      error: rejected(404, 'NOT_FOUND'),
      message: 'No encontramos esta cita. Actualiza tu lista de citas.',
    },
    {
      name: 'a missing patient role',
      error: rejected(403, 'FORBIDDEN'),
      message: 'Necesitas el rol de paciente para cancelar citas.',
    },
    {
      name: 'a missing patient profile',
      error: rejected(422, 'PATIENT_PROFILE_REQUIRED'),
      message: 'Necesitas completar tu perfil de paciente antes de cancelar citas.',
    },
  ])('explains $name', ({ error, message }) => {
    expect(describeCancellationError(error)).toBe(message)
  })

  it('reuses the messages of the appointment list for session and connection failures', () => {
    expect(describeCancellationError(new UnauthorizedError(null))).toBe('Tu sesión expiró. Vuelve a iniciar sesión.')
    expect(describeCancellationError(new NetworkError())).toBe('No se pudo conectar con el backend.')
  })

  it('explains a failure that did not come from the server', () => {
    expect(describeCancellationError(new Error('boom'))).toBe('Error inesperado al cancelar la cita.')
  })
})

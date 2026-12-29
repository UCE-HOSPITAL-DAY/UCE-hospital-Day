import { describe, expect, it } from 'vitest'
import { ApiRequestError, NetworkError, UnauthorizedError } from '@uce/shared'
import {
  describeCancellationError,
  describeReschedulingError,
} from '../components/appointments/appointment-errors'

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

describe('rescheduling errors', () => {
  it.each([
    {
      name: 'an appointment that is not confirmed',
      error: rejected(409, 'APPOINTMENT_NOT_CONFIRMED'),
      message: 'Solo se puede reprogramar una cita confirmada.',
    },
    {
      name: 'a deadline that has passed',
      error: rejected(422, 'RESCHEDULE_DEADLINE_PASSED'),
      message: 'Ya no puedes reprogramar esta cita: solo se puede hasta 30 minutos antes del inicio.',
    },
    {
      name: 'a slot that is no longer free',
      error: rejected(409, 'SLOT_UNAVAILABLE'),
      message: 'Ese horario ya no está disponible. Elige otro.',
    },
    {
      name: 'a new time outside the booking window',
      error: rejected(422, 'SLOT_OUTSIDE_BOOKING_WINDOW'),
      message: 'El nuevo horario debe empezar entre 1 y 24 horas desde ahora.',
    },
    {
      name: 'a patient limit that would be exceeded',
      error: rejected(422, 'PATIENT_QUOTA_EXCEEDED'),
      message: 'Con ese horario superarías tu límite de citas: máximo 2 activas y 1 por unidad y día.',
    },
    {
      name: 'a professional who no longer attends the unit',
      error: rejected(422, 'PROFESSIONAL_NOT_IN_CARE_UNIT'),
      message: 'El profesional ya no atiende en esta unidad. Cancela la cita y reserva de nuevo.',
    },
    {
      name: 'a missing patient profile',
      error: rejected(422, 'PATIENT_PROFILE_REQUIRED'),
      message: 'Necesitas completar tu perfil de paciente antes de reprogramar citas.',
    },
    {
      name: 'an appointment that is not found',
      error: rejected(404, 'NOT_FOUND'),
      message: 'No encontramos esta cita. Actualiza tu lista de citas.',
    },
    {
      name: 'a missing patient role',
      error: rejected(403, 'FORBIDDEN'),
      message: 'Necesitas el rol de paciente para reprogramar citas.',
    },
  ])('explains $name', ({ error, message }) => {
    expect(describeReschedulingError(error)).toBe(message)
  })

  it('reuses the messages of the appointment list for session, connection and unknown server failures', () => {
    expect(describeReschedulingError(new UnauthorizedError(null))).toBe('Tu sesión expiró. Vuelve a iniciar sesión.')
    expect(describeReschedulingError(new NetworkError())).toBe('No se pudo conectar con el backend.')
    expect(describeReschedulingError(rejected(500, 'INTERNAL_ERROR'))).toBe('El backend respondió con un error (500).')
  })

  it('explains a failure that did not come from the server', () => {
    expect(describeReschedulingError(new Error('boom'))).toBe('Error inesperado al reprogramar la cita.')
  })
})

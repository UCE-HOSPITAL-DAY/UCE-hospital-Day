import { describe, expect, it } from 'vitest'
import { ApiRequestError, NetworkError, RequestTimeoutError, UnauthorizedError } from '@uce/shared'
import { describeAgendaError, describeAttendanceError } from '../components/agenda/agenda-errors'

function rejected(status: number, code: string) {
  return new ApiRequestError(status, 'Rejected', { status, code, message: 'Rejected' })
}

describe('agenda loading errors', () => {
  it.each([
    {
      name: 'an expired session',
      error: new UnauthorizedError(),
      message: 'Tu sesión expiró. Vuelve a iniciar sesión.',
    },
    { name: 'a timeout', error: new RequestTimeoutError(10000), message: 'El backend no respondió a tiempo.' },
    { name: 'a lost connection', error: new NetworkError(), message: 'No se pudo conectar con el backend.' },
    {
      name: 'a missing professional role',
      error: rejected(403, 'FORBIDDEN'),
      message: 'Necesitas el rol de profesional para ver la agenda.',
    },
    { name: 'another answer', error: rejected(500, 'INTERNAL'), message: 'El backend respondió con un error (500).' },
    { name: 'an unexpected failure', error: new Error('boom'), message: 'Error inesperado al consultar la agenda.' },
  ])('explains $name', ({ error, message }) => {
    expect(describeAgendaError(error)).toBe(message)
  })
})

describe('attendance errors', () => {
  it.each([
    {
      name: 'another professional',
      error: rejected(403, 'FORBIDDEN'),
      message: 'Solo el profesional asignado puede registrar la asistencia de esta cita.',
    },
    {
      name: 'an appointment that is not found',
      error: rejected(404, 'NOT_FOUND'),
      message: 'No encontramos esta cita. Actualiza la agenda.',
    },
    {
      name: 'an appointment that is no longer confirmed',
      error: rejected(409, 'APPOINTMENT_NOT_CONFIRMED'),
      message: 'La asistencia ya se registró o la cita no está confirmada. Actualiza la agenda para ver su estado.',
    },
    { name: 'a lost connection', error: new NetworkError(), message: 'No se pudo conectar con el backend.' },
    { name: 'another answer', error: rejected(500, 'INTERNAL'), message: 'El backend respondió con un error (500).' },
    {
      name: 'an unexpected failure',
      error: new Error('boom'),
      message: 'Error inesperado al registrar la asistencia.',
    },
  ])('explains $name', ({ error, message }) => {
    expect(describeAttendanceError(error, 'ATTENDED')).toBe(message)
  })

  it.each([
    {
      outcome: 'ATTENDED' as const,
      message: 'Todavía no puedes marcarla como atendida: se registra desde la hora de inicio de la cita.',
    },
    {
      outcome: 'NO_SHOW' as const,
      message: 'Todavía no puedes marcarla como ausente: se registra desde la hora de fin de la cita.',
    },
  ])('explains when $outcome is recorded too early', ({ outcome, message }) => {
    expect(describeAttendanceError(rejected(422, 'ATTENDANCE_TOO_EARLY'), outcome)).toBe(message)
  })
})

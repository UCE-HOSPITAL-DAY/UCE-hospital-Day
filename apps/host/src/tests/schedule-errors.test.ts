import { describe, expect, it } from 'vitest'
import { ApiRequestError, NetworkError, RequestTimeoutError, UnauthorizedError } from '@uce/shared'
import { describeScheduleSaveError, describeSchedulesError } from '../components/admin/schedule-errors'

function rejected(status: number, code: string) {
  return new ApiRequestError(status, 'Rejected', { status, code, message: 'Rejected' })
}

describe('schedule loading errors', () => {
  it.each([
    { name: 'an expired session', error: new UnauthorizedError(null), message: 'Tu sesión expiró. Vuelve a iniciar sesión.' },
    { name: 'a timeout', error: new RequestTimeoutError(5000), message: 'El backend no respondió a tiempo.' },
    { name: 'a connection failure', error: new NetworkError(), message: 'No se pudo conectar con el backend.' },
    {
      name: 'a missing administrator role',
      error: rejected(403, 'FORBIDDEN'),
      message: 'Necesitas el rol de administrador para ver los horarios.',
    },
    {
      name: 'a professional that does not exist',
      error: rejected(404, 'NOT_FOUND'),
      message: 'Este profesional no existe. Vuelve a la lista de profesionales.',
    },
    { name: 'another server error', error: rejected(500, 'INTERNAL_ERROR'), message: 'El backend respondió con un error (500).' },
    { name: 'a failure that did not come from the server', error: new Error('boom'), message: 'Error inesperado al consultar los horarios.' },
  ])('explains $name', ({ error, message }) => {
    expect(describeSchedulesError(error)).toBe(message)
  })
})

describe('schedule saving errors', () => {
  it.each([
    {
      name: 'a block outside the institutional hours',
      error: rejected(422, 'SCHEDULE_OUTSIDE_INSTITUTIONAL_HOURS'),
      message: 'El horario debe ser de lunes a viernes, entre 07:30 y 16:00, en pasos de 15 minutos.',
    },
    {
      name: 'data that the backend does not accept',
      error: rejected(400, 'MALFORMED_REQUEST'),
      message: 'El backend no aceptó los datos. Revisa el día y las horas.',
    },
    { name: 'a block that no longer exists', error: rejected(404, 'NOT_FOUND'), message: 'Este horario ya no existe. Actualiza la lista.' },
    {
      name: 'a missing administrator role',
      error: rejected(403, 'FORBIDDEN'),
      message: 'Necesitas el rol de administrador para cambiar horarios.',
    },
    { name: 'an expired session', error: new UnauthorizedError(null), message: 'Tu sesión expiró. Vuelve a iniciar sesión.' },
    { name: 'a connection failure', error: new NetworkError(), message: 'No se pudo conectar con el backend.' },
    { name: 'another server error', error: rejected(500, 'INTERNAL_ERROR'), message: 'El backend respondió con un error (500).' },
    { name: 'a failure that did not come from the server', error: new Error('boom'), message: 'Error inesperado al guardar el horario.' },
  ])('explains $name', ({ error, message }) => {
    expect(describeScheduleSaveError(error)).toBe(message)
  })
})

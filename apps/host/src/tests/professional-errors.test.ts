import { describe, expect, it } from 'vitest'
import { ApiRequestError, NetworkError, RequestTimeoutError, UnauthorizedError } from '@uce/shared'
import { describeProfessionalSaveError, describeProfessionalsError } from '../components/admin/professional-errors'

function rejected(status: number, code: string) {
  return new ApiRequestError(status, 'Rejected', { status, code, message: 'Rejected' })
}

describe('professional loading errors', () => {
  it.each([
    { name: 'an expired session', error: new UnauthorizedError(null), message: 'Tu sesión expiró. Vuelve a iniciar sesión.' },
    { name: 'a timeout', error: new RequestTimeoutError(5000), message: 'El backend no respondió a tiempo.' },
    { name: 'a connection failure', error: new NetworkError(), message: 'No se pudo conectar con el backend.' },
    {
      name: 'a missing administrator role',
      error: rejected(403, 'FORBIDDEN'),
      message: 'Necesitas el rol de administrador para ver los profesionales.',
    },
    { name: 'another server error', error: rejected(500, 'INTERNAL_ERROR'), message: 'El backend respondió con un error (500).' },
    { name: 'a failure that did not come from the server', error: new Error('boom'), message: 'Error inesperado al consultar los profesionales.' },
  ])('explains $name', ({ error, message }) => {
    expect(describeProfessionalsError(error)).toBe(message)
  })
})

describe('professional saving errors', () => {
  it.each([
    {
      name: 'a care unit that cannot receive professionals',
      error: rejected(422, 'CARE_UNIT_NOT_ASSIGNABLE'),
      message: 'La unidad elegida ya no está disponible. Elige otra.',
    },
    {
      name: 'data that the backend does not accept',
      error: rejected(400, 'MALFORMED_REQUEST'),
      message: 'El backend no aceptó los datos. Revisa el nombre y la unidad.',
    },
    { name: 'a professional that no longer exists', error: rejected(404, 'NOT_FOUND'), message: 'Este profesional ya no existe. Actualiza la lista.' },
    {
      name: 'a missing administrator role',
      error: rejected(403, 'FORBIDDEN'),
      message: 'Necesitas el rol de administrador para cambiar profesionales.',
    },
    { name: 'an expired session', error: new UnauthorizedError(null), message: 'Tu sesión expiró. Vuelve a iniciar sesión.' },
    { name: 'a connection failure', error: new NetworkError(), message: 'No se pudo conectar con el backend.' },
    { name: 'another server error', error: rejected(500, 'INTERNAL_ERROR'), message: 'El backend respondió con un error (500).' },
    { name: 'a failure that did not come from the server', error: new Error('boom'), message: 'Error inesperado al guardar el profesional.' },
  ])('explains $name', ({ error, message }) => {
    expect(describeProfessionalSaveError(error)).toBe(message)
  })
})

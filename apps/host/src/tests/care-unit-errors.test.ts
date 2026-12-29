import { describe, expect, it } from 'vitest'
import { ApiRequestError, NetworkError, RequestTimeoutError, UnauthorizedError } from '@uce/shared'
import { describeCareUnitSaveError, describeCareUnitsError } from '../components/admin/care-unit-errors'

function rejected(status: number, code: string) {
  return new ApiRequestError(status, 'Rejected', { status, code, message: 'Rejected' })
}

describe('care unit loading errors', () => {
  it.each([
    { name: 'an expired session', error: new UnauthorizedError(null), message: 'Tu sesión expiró. Vuelve a iniciar sesión.' },
    { name: 'a timeout', error: new RequestTimeoutError(5000), message: 'El backend no respondió a tiempo.' },
    { name: 'a connection failure', error: new NetworkError(), message: 'No se pudo conectar con el backend.' },
    {
      name: 'a missing administrator role',
      error: rejected(403, 'FORBIDDEN'),
      message: 'Necesitas el rol de administrador para ver las unidades.',
    },
    { name: 'another server error', error: rejected(500, 'INTERNAL_ERROR'), message: 'El backend respondió con un error (500).' },
    { name: 'a failure that did not come from the server', error: new Error('boom'), message: 'Error inesperado al consultar las unidades.' },
  ])('explains $name', ({ error, message }) => {
    expect(describeCareUnitsError(error)).toBe(message)
  })
})

describe('care unit saving errors', () => {
  it.each([
    { name: 'a name that is taken', error: rejected(409, 'CARE_UNIT_NAME_TAKEN'), message: 'Ya existe otra unidad con ese nombre.' },
    {
      name: 'data that the backend does not accept',
      error: rejected(400, 'MALFORMED_REQUEST'),
      message: 'El backend no aceptó los datos. Revisa el nombre, el tipo y la tarifa.',
    },
    { name: 'a unit that no longer exists', error: rejected(404, 'NOT_FOUND'), message: 'Esta unidad ya no existe. Actualiza la lista.' },
    {
      name: 'a missing administrator role',
      error: rejected(403, 'FORBIDDEN'),
      message: 'Necesitas el rol de administrador para cambiar unidades.',
    },
    { name: 'an expired session', error: new UnauthorizedError(null), message: 'Tu sesión expiró. Vuelve a iniciar sesión.' },
    { name: 'a connection failure', error: new NetworkError(), message: 'No se pudo conectar con el backend.' },
    { name: 'another server error', error: rejected(500, 'INTERNAL_ERROR'), message: 'El backend respondió con un error (500).' },
    { name: 'a failure that did not come from the server', error: new Error('boom'), message: 'Error inesperado al guardar la unidad.' },
  ])('explains $name', ({ error, message }) => {
    expect(describeCareUnitSaveError(error)).toBe(message)
  })
})

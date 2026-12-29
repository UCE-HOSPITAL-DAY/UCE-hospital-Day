import { ApiRequestError, NetworkError, RequestTimeoutError, UnauthorizedError } from '@uce/shared'

/** Readable message for each way loading the professionals can fail. */
export function describeProfessionalsError(error: unknown): string {
  if (error instanceof UnauthorizedError) return 'Tu sesión expiró. Vuelve a iniciar sesión.'
  if (error instanceof RequestTimeoutError) return 'El backend no respondió a tiempo.'
  if (error instanceof NetworkError) return 'No se pudo conectar con el backend.'
  if (error instanceof ApiRequestError) {
    if (error.status === 403) return 'Necesitas el rol de administrador para ver los profesionales.'
    return `El backend respondió con un error (${error.status}).`
  }
  return 'Error inesperado al consultar los profesionales.'
}

/** Readable message for each way saving a professional can fail. */
export function describeProfessionalSaveError(error: unknown): string {
  if (!(error instanceof ApiRequestError)) return 'Error inesperado al guardar el profesional.'
  if (error.status === 403) return 'Necesitas el rol de administrador para cambiar profesionales.'
  if (error.status === 404) return 'Este profesional ya no existe. Actualiza la lista.'
  if (error.body?.code === 'CARE_UNIT_NOT_ASSIGNABLE') return 'La unidad elegida ya no está disponible. Elige otra.'
  if (error.body?.code === 'MALFORMED_REQUEST') {
    return 'El backend no aceptó los datos. Revisa el nombre y la unidad.'
  }
  return describeProfessionalsError(error)
}

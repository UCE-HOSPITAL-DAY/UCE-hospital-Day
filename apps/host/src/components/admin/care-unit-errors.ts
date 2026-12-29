import { ApiRequestError, NetworkError, RequestTimeoutError, UnauthorizedError } from '@uce/shared'

/** Readable message for each way loading the care units can fail. */
export function describeCareUnitsError(error: unknown): string {
  if (error instanceof UnauthorizedError) return 'Tu sesión expiró. Vuelve a iniciar sesión.'
  if (error instanceof RequestTimeoutError) return 'El backend no respondió a tiempo.'
  if (error instanceof NetworkError) return 'No se pudo conectar con el backend.'
  if (error instanceof ApiRequestError) {
    if (error.status === 403) return 'Necesitas el rol de administrador para ver las unidades.'
    return `El backend respondió con un error (${error.status}).`
  }
  return 'Error inesperado al consultar las unidades.'
}

/** Readable message for each way saving a care unit can fail. */
export function describeCareUnitSaveError(error: unknown): string {
  if (!(error instanceof ApiRequestError)) return 'Error inesperado al guardar la unidad.'
  if (error.status === 403) return 'Necesitas el rol de administrador para cambiar unidades.'
  if (error.status === 404) return 'Esta unidad ya no existe. Actualiza la lista.'
  if (error.body?.code === 'CARE_UNIT_NAME_TAKEN') return 'Ya existe otra unidad con ese nombre.'
  if (error.body?.code === 'MALFORMED_REQUEST') {
    return 'El backend no aceptó los datos. Revisa el nombre, el tipo y la tarifa.'
  }
  return describeCareUnitsError(error)
}

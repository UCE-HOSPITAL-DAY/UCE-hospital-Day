import {
  ApiRequestError,
  NetworkError,
  RequestTimeoutError,
  UnauthorizedError,
} from '@uce/shared'

/** Readable message for each way a catalog request can fail. */
export function describeCatalogError(error: unknown): string {
  if (error instanceof UnauthorizedError) return 'Sesión no válida o expirada (401).'
  if (error instanceof RequestTimeoutError) return 'El backend no respondió a tiempo.'
  if (error instanceof NetworkError) return 'No se pudo conectar con el backend.'
  if (error instanceof ApiRequestError) {
    if (error.status === 403) return 'Necesitas el rol de paciente.'
    if (error.status === 404) return 'La unidad ya no está disponible.'
    return `El backend respondió con un error (${error.status}).`
  }
  return 'Error inesperado al consultar el backend.'
}

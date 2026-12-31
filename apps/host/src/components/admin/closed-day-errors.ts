import { ApiRequestError, NetworkError, RequestTimeoutError, UnauthorizedError } from '@uce/shared'

/** Readable message for each way loading the closed days can fail. */
export function describeClosedDaysError(error: unknown): string {
  if (error instanceof UnauthorizedError) return 'Tu sesión expiró. Vuelve a iniciar sesión.'
  if (error instanceof RequestTimeoutError) return 'El backend no respondió a tiempo.'
  if (error instanceof NetworkError) return 'No se pudo conectar con el backend.'
  if (error instanceof ApiRequestError) {
    if (error.status === 403) return 'Necesitas el rol de administrador para ver los días cerrados.'
    return `El backend respondió con un error (${error.status}).`
  }
  return 'Error inesperado al consultar los días cerrados.'
}

/** Readable message for each way registering or removing a closed day can fail. */
export function describeClosedDaySaveError(error: unknown): string {
  if (!(error instanceof ApiRequestError)) return describeClosedDaysError(error)
  if (error.status === 404) return 'Este día cerrado ya no existe. Actualiza la lista.'
  if (error.body?.code === 'CLOSED_DAY_ALREADY_EXISTS') return 'Ese día ya está registrado como cerrado.'
  if (error.body?.code === 'CLOSED_DAY_NOT_ALLOWED') {
    return 'No se puede: solo de lunes a viernes, desde 12 meses antes hasta 36 horas antes de las 07:30 del día, y solo se quita antes de que empiece.'
  }
  if (error.body?.code === 'MALFORMED_REQUEST') return 'El backend no aceptó los datos. Revisa la fecha y la descripción.'
  return describeClosedDaysError(error)
}

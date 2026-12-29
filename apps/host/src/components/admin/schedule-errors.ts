import { ApiRequestError, NetworkError, RequestTimeoutError, UnauthorizedError } from '@uce/shared'
import { scheduleHours } from '../../config/schedules'

/** Readable message for each way loading the schedules can fail. */
export function describeSchedulesError(error: unknown): string {
  if (error instanceof UnauthorizedError) return 'Tu sesión expiró. Vuelve a iniciar sesión.'
  if (error instanceof RequestTimeoutError) return 'El backend no respondió a tiempo.'
  if (error instanceof NetworkError) return 'No se pudo conectar con el backend.'
  if (error instanceof ApiRequestError) {
    if (error.status === 403) return 'Necesitas el rol de administrador para ver los horarios.'
    if (error.status === 404) return 'Este profesional no existe. Vuelve a la lista de profesionales.'
    return `El backend respondió con un error (${error.status}).`
  }
  return 'Error inesperado al consultar los horarios.'
}

/** Readable message for each way saving a schedule block can fail. */
export function describeScheduleSaveError(error: unknown): string {
  if (!(error instanceof ApiRequestError)) return 'Error inesperado al guardar el horario.'
  if (error.status === 403) return 'Necesitas el rol de administrador para cambiar horarios.'
  if (error.status === 404) return 'Este horario ya no existe. Actualiza la lista.'
  if (error.body?.code === 'SCHEDULE_OUTSIDE_INSTITUTIONAL_HOURS') {
    return `El horario debe ser de lunes a viernes, entre ${scheduleHours.opening} y ${scheduleHours.closing}, en pasos de 15 minutos.`
  }
  if (error.body?.code === 'MALFORMED_REQUEST') {
    return 'El backend no aceptó los datos. Revisa el día y las horas.'
  }
  return describeSchedulesError(error)
}

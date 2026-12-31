import { ApiRequestError, NetworkError, RequestTimeoutError, UnauthorizedError } from '@uce/shared'

/** Readable message for each way loading the appointments, units or professionals can fail. */
export function describeAdminAppointmentsError(error: unknown): string {
  if (error instanceof UnauthorizedError) return 'Tu sesión expiró. Vuelve a iniciar sesión.'
  if (error instanceof RequestTimeoutError) return 'El backend no respondió a tiempo.'
  if (error instanceof NetworkError) return 'No se pudo conectar con el backend.'
  if (error instanceof ApiRequestError) {
    if (error.status === 403) return 'Necesitas el rol de administrador para ver las citas.'
    return `El backend respondió con un error (${error.status}).`
  }
  return 'Error inesperado al consultar las citas.'
}

/** Readable message for each way cancelling an appointment for the hospital can fail. */
export function describeAdminCancellationError(error: unknown): string {
  if (!(error instanceof ApiRequestError)) return describeAdminAppointmentsError(error)
  if (error.status === 404) return 'Esta cita ya no existe. Actualiza la lista.'
  if (error.body?.code === 'APPOINTMENT_NOT_ACTIVE') return 'La cita ya no está activa. Actualiza la lista.'
  if (error.body?.code === 'CANCELLATION_REASON_REQUIRED') return 'Escribe el motivo, de 1 a 500 caracteres.'
  return describeAdminAppointmentsError(error)
}

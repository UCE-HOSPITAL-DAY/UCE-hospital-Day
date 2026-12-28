import {
  ApiRequestError,
  NetworkError,
  RequestTimeoutError,
  UnauthorizedError,
} from '@uce/shared'

/** Readable message for each way loading the patient's appointments can fail. */
export function describeAppointmentsError(error: unknown): string {
  if (error instanceof UnauthorizedError) return 'Tu sesión expiró. Vuelve a iniciar sesión.'
  if (error instanceof RequestTimeoutError) return 'El backend no respondió a tiempo.'
  if (error instanceof NetworkError) return 'No se pudo conectar con el backend.'
  if (error instanceof ApiRequestError) {
    if (error.status === 403) return 'Necesitas el rol de paciente para ver tus citas.'
    return `El backend respondió con un error (${error.status}).`
  }
  return 'Error inesperado al consultar tus citas.'
}

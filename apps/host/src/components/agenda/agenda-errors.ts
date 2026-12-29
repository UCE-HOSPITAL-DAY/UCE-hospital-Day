import {
  ApiRequestError,
  NetworkError,
  RequestTimeoutError,
  UnauthorizedError,
  type AttendanceOutcome,
} from '@uce/shared'

/** Message for a failure that is not an answer of the backend, or undefined when the backend answered. */
function connectionMessage(error: unknown): string | undefined {
  if (error instanceof UnauthorizedError) return 'Tu sesión expiró. Vuelve a iniciar sesión.'
  if (error instanceof RequestTimeoutError) return 'El backend no respondió a tiempo.'
  if (error instanceof NetworkError) return 'No se pudo conectar con el backend.'
  return undefined
}

/** Readable message for each way loading the professional agenda can fail. */
export function describeAgendaError(error: unknown): string {
  const connection = connectionMessage(error)
  if (connection) return connection
  if (error instanceof ApiRequestError) {
    if (error.status === 403) return 'Necesitas el rol de profesional para ver la agenda.'
    return `El backend respondió con un error (${error.status}).`
  }
  return 'Error inesperado al consultar la agenda.'
}

const tooEarlyMessages = {
  ATTENDED: 'Todavía no puedes marcarla como atendida: se registra desde la hora de inicio de la cita.',
  NO_SHOW: 'Todavía no puedes marcarla como ausente: se registra desde la hora de fin de la cita.',
} as const satisfies Record<AttendanceOutcome, string>

/** Readable message for each way recording an attendance result can fail (BR-17). */
export function describeAttendanceError(error: unknown, outcome: AttendanceOutcome): string {
  const connection = connectionMessage(error)
  if (connection) return connection
  if (!(error instanceof ApiRequestError)) return 'Error inesperado al registrar la asistencia.'
  if (error.status === 403) return 'Solo el profesional asignado puede registrar la asistencia de esta cita.'
  if (error.status === 404) return 'No encontramos esta cita. Actualiza la agenda.'
  if (error.body?.code === 'APPOINTMENT_NOT_CONFIRMED') {
    return 'La asistencia ya se registró o la cita no está confirmada. Actualiza la agenda para ver su estado.'
  }
  if (error.body?.code === 'ATTENDANCE_TOO_EARLY') return tooEarlyMessages[outcome]
  return `El backend respondió con un error (${error.status}).`
}

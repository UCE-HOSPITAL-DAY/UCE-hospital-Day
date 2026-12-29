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

/** Readable message for each way cancelling an appointment can fail. */
export function describeCancellationError(error: unknown): string {
  if (!(error instanceof ApiRequestError)) return 'Error inesperado al cancelar la cita.'
  if (error.status === 403) return 'Necesitas el rol de paciente para cancelar citas.'
  if (error.status === 404) return 'No encontramos esta cita. Actualiza tu lista de citas.'
  if (error.body?.code === 'APPOINTMENT_NOT_ACTIVE') {
    return 'Esta cita ya no está activa, así que no se puede cancelar.'
  }
  if (error.body?.code === 'CANCELLATION_DEADLINE_PASSED') {
    return 'Ya no puedes cancelar esta cita: solo se puede hasta 30 minutos antes del inicio.'
  }
  if (error.body?.code === 'PATIENT_PROFILE_REQUIRED') {
    return 'Necesitas completar tu perfil de paciente antes de cancelar citas.'
  }
  return describeAppointmentsError(error)
}

const reschedulingMessagesByCode: Record<string, string> = {
  APPOINTMENT_NOT_CONFIRMED: 'Solo se puede reprogramar una cita confirmada.',
  RESCHEDULE_DEADLINE_PASSED:
    'Ya no puedes reprogramar esta cita: solo se puede hasta 30 minutos antes del inicio.',
  SLOT_UNAVAILABLE: 'Ese horario ya no está disponible. Elige otro.',
  SLOT_OUTSIDE_BOOKING_WINDOW: 'El nuevo horario debe empezar entre 1 y 24 horas desde ahora.',
  PATIENT_QUOTA_EXCEEDED:
    'Con ese horario superarías tu límite de citas: máximo 2 activas y 1 por unidad y día.',
  PROFESSIONAL_NOT_IN_CARE_UNIT:
    'El profesional ya no atiende en esta unidad. Cancela la cita y reserva de nuevo.',
  PATIENT_PROFILE_REQUIRED: 'Necesitas completar tu perfil de paciente antes de reprogramar citas.',
}

/** Readable message for each way rescheduling an appointment can fail. */
export function describeReschedulingError(error: unknown): string {
  if (!(error instanceof ApiRequestError)) return 'Error inesperado al reprogramar la cita.'
  if (error.status === 403) return 'Necesitas el rol de paciente para reprogramar citas.'
  if (error.status === 404) return 'No encontramos esta cita. Actualiza tu lista de citas.'
  const code = error.body?.code
  return (code && reschedulingMessagesByCode[code]) || describeAppointmentsError(error)
}

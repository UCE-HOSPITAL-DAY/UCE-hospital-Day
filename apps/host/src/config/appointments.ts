import type { BillingMode } from '@uce/shared'

/** Appointments are always shown in the hospital's local time. */
export const clinicTimeZone = 'America/Guayaquil'

/** Appointments on each page of "Mis citas". */
export const historyPageSize = 10

/**
 * A patient may cancel or reschedule up to and including this many minutes before the start (BR-06,
 * BR-23). The backend applies the same limit.
 */
export const changeDeadlineMinutes = 30

export const billingModeLabels = {
  FREE_STUDENT: 'Sin costo · estudiante UCE',
  SANDBOX_PAYMENT_REQUIRED: 'Pago en línea',
} as const satisfies Record<BillingMode, string>

/** Why an appointment was cancelled, when the patient should know it. */
export const cancellationReasonLabels: Partial<Record<string, string>> = {
  PAYMENT_EXPIRED: 'Se canceló porque el pago no se completó a tiempo.',
  ADMIN_CANCELLED: 'El hospital canceló esta cita. Comunícate con el Hospital del Día para más información.',
}

/** Appointments on each page of the administrator's list. */
export const adminAppointmentPageSize = 10

/** Same limit as the note column of the backend (scheduling.appointment_events). */
export const adminCancellationReasonLimit = 500

import type { BillingMode } from '@uce/shared'

/** Appointments are always shown in the hospital's local time. */
export const clinicTimeZone = 'America/Guayaquil'

/** Appointments on each page of "Mis citas". */
export const historyPageSize = 10

export const billingModeLabels = {
  FREE_STUDENT: 'Sin costo · estudiante UCE',
  SANDBOX_PAYMENT_REQUIRED: 'Pago en línea',
} as const satisfies Record<BillingMode, string>

/** Why an appointment was cancelled, when the patient should know it. */
export const cancellationReasonLabels: Partial<Record<string, string>> = {
  PAYMENT_EXPIRED: 'Se canceló porque el pago no se completó a tiempo.',
}

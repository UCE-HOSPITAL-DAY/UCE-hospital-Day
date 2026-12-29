import type { AppointmentStatus } from '../styles/colors'

export type BillingMode = 'FREE_STUDENT' | 'SANDBOX_PAYMENT_REQUIRED'

/** Result a professional records for a CONFIRMED appointment; both are final (BR-17). */
export type AttendanceOutcome = 'ATTENDED' | 'NO_SHOW'

export interface BookAppointmentRequest {
  professionalId: string
  careUnitId: string
  slotStart: string
}

export interface BookedAppointment {
  appointmentId: string
  status: AppointmentStatus
  billingMode: BillingMode
  professionalId: string
  careUnitId: string
  start: string
  end: string
  amountMinor?: number
  currency?: string
  holdExpiresAt?: string
}

/** One appointment of GET /api/v1/appointments/me, in UTC (ISO 8601). */
export interface AppointmentSummary {
  appointmentId: string
  professionalId: string
  careUnitId: string
  start: string
  end: string
  status: AppointmentStatus
  billingMode: BillingMode
  /** Only for a cancelled appointment, for example PAYMENT_EXPIRED. */
  cancellationReason?: string
}

/** One page of the signed-in patient's appointments, the most recent first. */
export interface AppointmentHistory {
  items: AppointmentSummary[]
  /** Zero-based page number. */
  page: number
  size: number
  totalItems: number
}

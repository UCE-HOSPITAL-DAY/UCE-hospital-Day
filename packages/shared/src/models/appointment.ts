import type { AppointmentStatus } from '../styles/colors'

export type BillingMode = 'FREE_STUDENT' | 'SANDBOX_PAYMENT_REQUIRED'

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

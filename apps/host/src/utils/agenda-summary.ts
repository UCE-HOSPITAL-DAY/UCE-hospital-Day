import type { AppointmentStatus, AppointmentSummary } from '@uce/shared'

/** How many appointments of one day are in each situation the professional tracks. */
export interface AgendaSummary {
  total: number
  attended: number
  /** Confirmed appointments still waiting for the attendance result. */
  pending: number
  noShow: number
}

/** Counts the day's appointments. Any other status, such as CANCELLED or PENDING, counts only in the total. */
export function summarizeAgenda(appointments: AppointmentSummary[]): AgendaSummary {
  const count = (status: AppointmentStatus) => appointments.filter((item) => item.status === status).length
  return {
    total: appointments.length,
    attended: count('ATTENDED'),
    pending: count('CONFIRMED'),
    noShow: count('NO_SHOW'),
  }
}

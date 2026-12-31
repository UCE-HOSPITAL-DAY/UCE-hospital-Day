import type { AppointmentStatus, AppointmentSummary } from '@uce/shared'
import { changeDeadlineMinutes } from '../config/appointments'

export const activeAppointmentLimit = 2

const activeStatuses: AppointmentStatus[] = ['PENDING', 'CONFIRMED']

/**
 * Appointments that still use a place of the patient quota: PENDING or CONFIRMED and not ended yet, the
 * same rule as the backend (BR-04). One that ends exactly now no longer counts; one in progress does.
 */
export function activeAppointments(appointments: AppointmentSummary[], now: Date): AppointmentSummary[] {
  return appointments.filter(
    (appointment) => activeStatuses.includes(appointment.status) && new Date(appointment.end) > now,
  )
}

export function nextAppointment(appointments: AppointmentSummary[], now: Date): AppointmentSummary | undefined {
  return activeAppointments(appointments, now)
    .filter((appointment) => new Date(appointment.start) > now)
    .sort((a, b) => new Date(a.start).getTime() - new Date(b.start).getTime())[0]
}

/** True when less than 30 minutes remain before the start; at exactly 30 the patient can still change it. */
export function isChangeDeadlinePassed(appointment: AppointmentSummary, now: Date): boolean {
  return new Date(appointment.start).getTime() - now.getTime() < changeDeadlineMinutes * 60_000
}

export function canTryToCancel(appointment: AppointmentSummary, now: Date): boolean {
  return activeStatuses.includes(appointment.status) && new Date(appointment.start) > now
}

export function canTryToReschedule(appointment: AppointmentSummary, now: Date): boolean {
  return appointment.status === 'CONFIRMED' && new Date(appointment.start) > now
}
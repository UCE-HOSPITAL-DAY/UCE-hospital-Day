import type { AppointmentStatus, AppointmentSummary } from '@uce/shared'

export const activeAppointmentLimit = 2

const activeStatuses: AppointmentStatus[] = ['PENDING', 'CONFIRMED']

export function activeAppointments(appointments: AppointmentSummary[]): AppointmentSummary[] {
  return appointments.filter((appointment) => activeStatuses.includes(appointment.status))
}

export function nextAppointment(appointments: AppointmentSummary[], now: Date): AppointmentSummary | undefined {
  return activeAppointments(appointments)
    .filter((appointment) => new Date(appointment.start) > now)
    .sort((a, b) => new Date(a.start).getTime() - new Date(b.start).getTime())[0]
}

export function canTryToCancel(appointment: AppointmentSummary, now: Date): boolean {
  return activeStatuses.includes(appointment.status) && new Date(appointment.start) > now
}

export function canTryToReschedule(appointment: AppointmentSummary, now: Date): boolean {
  return appointment.status === 'CONFIRMED' && new Date(appointment.start) > now
}
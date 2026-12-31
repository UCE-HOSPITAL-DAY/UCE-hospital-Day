import type { ScheduleDay } from '@uce/shared'

/** Weekdays of the institutional hours in the order of the week, named as the administrator reads them. */
export const scheduleDayLabels: Record<ScheduleDay, string> = {
  MONDAY: 'Lunes',
  TUESDAY: 'Martes',
  WEDNESDAY: 'Miércoles',
  THURSDAY: 'Jueves',
  FRIDAY: 'Viernes',
}

export const scheduleDays = Object.keys(scheduleDayLabels) as ScheduleDay[]

/** Institutional hours the backend accepts (BR-01): blocks start and end on a 15-minute step. */
export const scheduleHours = { opening: '07:30', closing: '16:00', stepSeconds: 900 } as const

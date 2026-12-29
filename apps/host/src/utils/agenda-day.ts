/**
 * Days of the professional agenda. A day is an ISO date (yyyy-MM-dd) of the clinic's time zone, the form
 * the API expects, so it never depends on the time zone of the device.
 */

/** Today in the given time zone, for example "2027-03-01". */
export function todayIn(timeZone: string, now: Date = new Date()): string {
  // The en-CA locale writes dates as yyyy-MM-dd.
  return new Intl.DateTimeFormat('en-CA', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(now)
}

/** The day that comes `days` after the given one, or before it when `days` is negative. */
export function shiftDay(day: string, days: number): string {
  const date = new Date(`${day}T00:00:00Z`)
  date.setUTCDate(date.getUTCDate() + days)
  return date.toISOString().slice(0, 10)
}

/** Heading of a day, for example "Jueves, 10 de diciembre". */
export function formatAgendaDay(day: string): string {
  // The day is already a calendar date, so it is formatted in UTC to keep it unchanged.
  const text = new Intl.DateTimeFormat('es-EC', {
    timeZone: 'UTC',
    weekday: 'long',
    day: 'numeric',
    month: 'long',
  }).format(new Date(`${day}T00:00:00Z`))
  return text.charAt(0).toUpperCase() + text.slice(1)
}

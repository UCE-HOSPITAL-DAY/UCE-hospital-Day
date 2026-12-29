/** Local date of an instant, for example "miércoles, 16 de diciembre". */
export function formatSlotDay(instant: string, timeZone: string): string {
  return new Intl.DateTimeFormat('es-EC', {
    timeZone,
    weekday: 'long',
    day: 'numeric',
    month: 'long',
  }).format(new Date(instant))
}

/** Local time of an instant in 24-hour format, for example "07:30". */
export function formatSlotTime(instant: string, timeZone: string): string {
  return new Intl.DateTimeFormat('es-EC', {
    timeZone,
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).format(new Date(instant))
}

/** Local date of an instant with its year, for example "lunes, 1 de marzo de 2027". */
export function formatSlotDate(instant: string, timeZone: string): string {
  return new Intl.DateTimeFormat('es-EC', {
    timeZone,
    weekday: 'long',
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  }).format(new Date(instant))
}

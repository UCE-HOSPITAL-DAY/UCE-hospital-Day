import { Alert, Stack } from '@mui/material'
import { clinicTimeZone } from '../../config/appointments'
import { useClosedDayNotices } from '../../hooks/useClosedDayNotices'
import { shiftDay, todayIn } from '../../utils/agenda-day'

/** A closed day in words, for example "viernes, 1 de enero"; the date is already local, so it stays in UTC. */
function formatNoticeDay(date: string): string {
  return new Intl.DateTimeFormat('es-EC', {
    timeZone: 'UTC',
    weekday: 'long',
    day: 'numeric',
    month: 'long',
  }).format(new Date(`${date}T00:00:00Z`))
}

/**
 * Tells the patient which days of the booking window (today and tomorrow, BR-05) have no attention
 * because the hospital closed them (BR-14), so an empty list of slots is not a mystery.
 */
export default function ClosedDayNotices() {
  const today = todayIn(clinicTimeZone)
  const notices = useClosedDayNotices(today, shiftDay(today, 1))
  if (notices.length === 0) return null

  return (
    <Stack spacing={1}>
      {notices.map((notice) => (
        <Alert key={notice.date} severity="info">
          El {formatNoticeDay(notice.date)} no hay atención{notice.description ? ` (${notice.description})` : ''}.
        </Alert>
      ))}
    </Stack>
  )
}

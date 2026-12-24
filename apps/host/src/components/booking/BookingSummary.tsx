import { Box, Paper, Typography } from '@mui/material'
import type { AvailabilitySlot, CareUnit, Professional } from '@uce/shared'
import { formatSlotDay, formatSlotTime } from '../../utils/slot-format'
import NoticeBanner from '../ui/NoticeBanner'

export interface BookingSummaryProps {
  careUnit: CareUnit | null
  professional: Professional | null
  slot: AvailabilitySlot | null
  /** Time zone sent by the backend with the slots, or null while there are none. */
  timeZone: string | null
}

function describeSlot(slot: AvailabilitySlot, timeZone: string): string {
  const start = formatSlotTime(slot.start, timeZone)
  const end = formatSlotTime(slot.end, timeZone)
  return `${formatSlotDay(slot.start, timeZone)}, de ${start} a ${end}`
}

/** Shows the current choices and the booking window rule (BR-05), which the backend enforces. */
export default function BookingSummary({
  careUnit,
  professional,
  slot,
  timeZone,
}: BookingSummaryProps) {
  const rows = [
    { term: 'Unidad', detail: careUnit?.name },
    { term: 'Profesional', detail: professional?.displayName },
    { term: 'Horario', detail: slot && timeZone ? describeSlot(slot, timeZone) : undefined },
  ]

  return (
    <Paper
      component="section"
      variant="outlined"
      aria-labelledby="booking-summary-title"
      sx={{ p: { xs: 2, sm: 3 } }}
    >
      <Typography id="booking-summary-title" variant="h2">
        Resumen de la cita
      </Typography>
      <Box component="dl" sx={{ my: 2 }}>
        {rows.map(({ term, detail }) => (
          <Box key={term} sx={{ py: 1 }}>
            <Typography component="dt" variant="body2" sx={{ color: 'text.secondary' }}>
              {term}
            </Typography>
            <Typography
              component="dd"
              sx={{ m: 0, fontWeight: detail ? 600 : 400, overflowWrap: 'anywhere' }}
            >
              {detail ?? 'Sin elegir'}
            </Typography>
          </Box>
        ))}
      </Box>
      <NoticeBanner
        kicker="Regla de reserva"
        title="Reserva entre 24 horas y 1 hora antes del inicio"
      />
    </Paper>
  )
}

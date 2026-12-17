import {
  Alert,
  CircularProgress,
  FormControl,
  FormControlLabel,
  FormLabel,
  Radio,
  RadioGroup,
  Stack,
  Typography,
} from '@mui/material'
import type { AvailabilitySlot } from '@uce/shared'
import type { AvailabilityState } from '../hooks/useProfessionalAvailability'

export interface AvailabilitySlotSelectProps {
  state: AvailabilityState
  /** The chosen slot, or null when none is chosen. */
  value: AvailabilitySlot | null
  onChange: (slot: AvailabilitySlot | null) => void
}

interface SlotDay {
  label: string
  slots: AvailabilitySlot[]
}

/** Groups the slots by their local date, keeping the order sent by the backend. */
function groupByDay(slots: AvailabilitySlot[], timeZone: string): SlotDay[] {
  const dayFormat = new Intl.DateTimeFormat('es-EC', {
    timeZone,
    weekday: 'long',
    day: 'numeric',
    month: 'long',
  })
  const days: SlotDay[] = []
  for (const slot of slots) {
    const label = dayFormat.format(new Date(slot.start))
    const lastDay = days[days.length - 1]
    if (lastDay?.label === label) lastDay.slots.push(slot)
    else days.push({ label, slots: [slot] })
  }
  return days
}

/** Shows the free slots in the time zone sent by the backend; choosing one does not hold it. */
export default function AvailabilitySlotSelect({ state, value, onChange }: AvailabilitySlotSelectProps) {
  if (state.status === 'idle') {
    return (
      <Typography sx={{ color: 'text.secondary' }}>
        Elige primero un profesional para ver sus horarios.
      </Typography>
    )
  }
  if (state.status === 'loading') {
    return (
      <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
        <CircularProgress size={20} />
        <Typography>Cargando horarios…</Typography>
      </Stack>
    )
  }
  if (state.status === 'error') {
    return <Alert severity="error">Horarios: {state.message}</Alert>
  }

  const { slots, timeZone } = state.availability
  if (slots.length === 0) {
    return (
      <Alert severity="info">
        Este profesional no tiene horarios disponibles en las próximas 24 horas.
      </Alert>
    )
  }

  const timeFormat = new Intl.DateTimeFormat('es-EC', {
    timeZone,
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  })

  return (
    <FormControl component="fieldset">
      <FormLabel component="legend">Horario disponible</FormLabel>
      <Stack spacing={1.5}>
        {groupByDay(slots, timeZone).map((day, index) => {
          const headingId = `availability-day-${index}`
          return (
            <Stack key={day.label} spacing={0.5}>
              <Typography id={headingId} variant="subtitle2" sx={{ textTransform: 'capitalize' }}>
                {day.label}
              </Typography>
              <RadioGroup
                row
                aria-labelledby={headingId}
                value={value?.start ?? ''}
                onChange={(event) => {
                  onChange(slots.find((slot) => slot.start === event.target.value) ?? null)
                }}
              >
                {day.slots.map((slot) => (
                  <FormControlLabel
                    key={slot.start}
                    value={slot.start}
                    control={<Radio />}
                    label={timeFormat.format(new Date(slot.start))}
                  />
                ))}
              </RadioGroup>
            </Stack>
          )
        })}
      </Stack>
      <Alert severity="info" sx={{ mt: 2 }}>
        Elegir un horario no lo reserva: la disponibilidad se confirma al agendar la cita.
      </Alert>
    </FormControl>
  )
}
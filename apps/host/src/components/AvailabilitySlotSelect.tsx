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
import { shape } from '@uce/shared'
import type { AvailabilitySlot } from '@uce/shared'
import type { AvailabilityState } from '../hooks/useProfessionalAvailability'
import { focusRingStyles } from '../styles/theme'
import { formatSlotDay, formatSlotTime } from '../utils/slot-format'

export interface AvailabilitySlotSelectProps {
  state: AvailabilityState
  /** The chosen slot, or null when none is chosen. */
  value: AvailabilitySlot | null
  onChange: (slot: AvailabilitySlot | null) => void
}

/** Draws a radio as a button: the native radio stays on top, invisible, to keep its semantics. */
const slotButtonStyles = {
  position: 'relative',
  m: 0,
  '& .MuiRadio-root': { position: 'absolute', inset: 0, zIndex: 1, p: 0, opacity: 0 },
  '& .MuiFormControlLabel-label': {
    display: 'grid',
    placeItems: 'center',
    width: '100%',
    minHeight: 44,
    border: 1,
    borderColor: 'text.secondary',
    borderRadius: 1,
    bgcolor: 'background.paper',
    fontWeight: 600,
  },
  '&:hover .MuiFormControlLabel-label': { borderColor: 'info.main' },
  '& .Mui-checked + .MuiFormControlLabel-label': {
    borderColor: 'primary.main',
    bgcolor: 'primary.main',
    color: 'primary.contrastText',
  },
  '& .Mui-focusVisible + .MuiFormControlLabel-label': focusRingStyles,
} as const

interface SlotDay {
  label: string
  slots: AvailabilitySlot[]
}

/** Groups the slots by their local date, keeping the order sent by the backend. */
function groupByDay(slots: AvailabilitySlot[], timeZone: string): SlotDay[] {
  const days: SlotDay[] = []
  for (const slot of slots) {
    const label = formatSlotDay(slot.start, timeZone)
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

  return (
    <FormControl component="fieldset" fullWidth>
      <FormLabel component="legend" sx={{ mb: 1.5 }}>Horario disponible</FormLabel>
      <Stack spacing={3}>
        {groupByDay(slots, timeZone).map((day, index) => {
          const headingId = `availability-day-${index}`
          return (
            <Stack key={day.label} spacing={1.5}>
              <Typography
                id={headingId}
                variant="body2"
                sx={{
                  alignSelf: 'flex-start',
                  px: 2,
                  py: 0.75,
                  borderRadius: `${shape.radius.pill}px`,
                  bgcolor: 'primary.light',
                  color: 'primary.main',
                  fontWeight: 600,
                  '&::first-letter': { textTransform: 'uppercase' },
                }}
              >
                {day.label}
              </Typography>
              <RadioGroup
                row
                aria-labelledby={headingId}
                sx={{
                  display: 'grid',
                  gap: 1,
                  gridTemplateColumns: 'repeat(auto-fill, minmax(80px, 1fr))',
                }}
                value={value?.start ?? ''}
                onChange={(event) => {
                  onChange(slots.find((slot) => slot.start === event.target.value) ?? null)
                }}
              >
                {day.slots.map((slot) => (
                  <FormControlLabel
                    key={slot.start}
                    value={slot.start}
                    control={<Radio disableRipple />}
                    label={formatSlotTime(slot.start, timeZone)}
                    sx={slotButtonStyles}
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
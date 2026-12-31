import { useId, useState } from 'react'
import { Box, Button, ButtonBase, Dialog, DialogActions, DialogContent, DialogTitle, Stack, Typography } from '@mui/material'
import { alpha } from '@mui/material/styles'
import type { Theme } from '@mui/material/styles'
import type { AvailabilitySlot } from '@uce/shared'
import type { AvailabilityState } from '../../hooks/useProfessionalAvailability'
import { clinicTimeZone } from '../../config/appointments'
import { useClosedDayNotices } from '../../hooks/useClosedDayNotices'
import { todayIn } from '../../utils/agenda-day'
import AvailabilitySlotSelect from '../AvailabilitySlotSelect'

interface BookingCalendarProps {
  state: AvailabilityState
  value: AvailabilitySlot | null
  onChange: (slot: AvailabilitySlot | null) => void
  onRetry: () => void
}

const weekdays = ['Lun', 'Mar', 'Mié', 'Jue', 'Vie', 'Sáb', 'Dom']

/** Light background of each day state, so the dark text keeps its contrast; the legend uses the same colors. */
const stateColors = {
  available: (theme: Theme) => alpha(theme.palette.success.main, 0.18),
  closed: (theme: Theme) => alpha(theme.palette.error.main, 0.14),
  weekend: (theme: Theme) => theme.palette.action.selected,
  unavailable: (theme: Theme) => theme.palette.background.paper,
}

/** On phones a cell is too narrow for the state text: it stays for screen readers and the colors and legend show it. */
const hiddenOnPhones = {
  position: { xs: 'absolute', sm: 'static' },
  width: { xs: 1, sm: 'auto' },
  height: { xs: 1, sm: 'auto' },
  overflow: { xs: 'hidden', sm: 'visible' },
  clip: { xs: 'rect(0 0 0 0)', sm: 'auto' },
  whiteSpace: { xs: 'nowrap', sm: 'normal' },
} as const

/** A date of the calendar (yyyy-MM-dd) in words; the date is already local, so it stays in UTC. */
function formatDay(date: string, options: Intl.DateTimeFormatOptions): string {
  return new Intl.DateTimeFormat('es-EC', { timeZone: 'UTC', ...options }).format(new Date(`${date}T00:00:00Z`))
}

/** The first day (yyyy-MM-01) of the month that is `months` after the given one. */
function shiftMonth(firstDay: string, months: number): string {
  const date = new Date(`${firstDay}T00:00:00Z`)
  date.setUTCMonth(date.getUTCMonth() + months)
  return date.toISOString().slice(0, 10)
}

/** Every date of the month, plus the empty cells before the 1st so that weeks start on Monday. */
function monthCells(firstDay: string): (string | null)[] {
  const start = new Date(`${firstDay}T00:00:00Z`)
  const daysInMonth = new Date(Date.UTC(start.getUTCFullYear(), start.getUTCMonth() + 1, 0)).getUTCDate()
  const leading = (start.getUTCDay() + 6) % 7
  const days = Array.from({ length: daysInMonth }, (_, index) => `${firstDay.slice(0, 8)}${String(index + 1).padStart(2, '0')}`)
  return [...Array<null>(leading).fill(null), ...days]
}

/**
 * Month view of the booking page (DP-357). Only a day with free slots of the chosen professional can be
 * opened; it shows those slots in a dialog. Closed days (BR-14) and weekends (BR-01) say why there is no
 * attention. The free slots still come from the 24-hour window of BR-05.
 */
export default function BookingCalendar({ state, value, onChange, onRetry }: BookingCalendarProps) {
  const titleId = useId()
  // null follows the slots: the calendar opens on the month of the first free slot, or on this month.
  const [chosenMonth, setChosenMonth] = useState<string | null>(null)
  const [openDay, setOpenDay] = useState<string | null>(null)

  const availability = state.status === 'success' ? state.availability : null
  const timeZone = availability?.timeZone ?? clinicTimeZone
  const slotsByDay = new Map<string, AvailabilitySlot[]>()
  for (const slot of availability?.slots ?? []) {
    const day = todayIn(timeZone, new Date(slot.start))
    slotsByDay.set(day, [...(slotsByDay.get(day) ?? []), slot])
  }
  const firstSlotDay = availability?.slots[0] ? todayIn(timeZone, new Date(availability.slots[0].start)) : null
  const month = chosenMonth ?? `${(firstSlotDay ?? todayIn(clinicTimeZone)).slice(0, 8)}01`
  const cells = monthCells(month)
  const lastDay = cells[cells.length - 1] ?? month
  const notices = useClosedDayNotices(month, lastDay)

  // Without slots to show, the selector explains why (no professional yet, loading or an error).
  if (state.status !== 'success') {
    return <AvailabilitySlotSelect state={state} value={value} onChange={onChange} onRetry={onRetry} />
  }

  const closedDescriptions = new Map(notices.map((notice) => [notice.date, notice.description]))
  const openSlots = openDay ? (slotsByDay.get(openDay) ?? []) : []

  return (
    <Stack spacing={2}>
      <Stack direction="row" sx={{ alignItems: 'center', justifyContent: 'space-between' }}>
        <Button aria-label="Mes anterior" onClick={() => setChosenMonth(shiftMonth(month, -1))} sx={{ minHeight: 44 }}>
          {'<'}
        </Button>
        <Typography variant="h3" component="p" sx={{ '&::first-letter': { textTransform: 'uppercase' } }}>
          {formatDay(month, { month: 'long', year: 'numeric' })}
        </Typography>
        <Button aria-label="Mes siguiente" onClick={() => setChosenMonth(shiftMonth(month, 1))} sx={{ minHeight: 44 }}>
          {'>'}
        </Button>
      </Stack>
      <Box
        sx={{ display: 'grid', gap: 0.5, gridTemplateColumns: 'repeat(7, minmax(0, 1fr))' }}
      >
        {weekdays.map((weekday) => (
          <Typography key={weekday} variant="body2" sx={{ fontWeight: 600, textAlign: 'center' }}>
            {weekday}
          </Typography>
        ))}
        {cells.map((day, index) => {
          if (!day) return <Box key={`empty-${index}`} />
          const daySlots = slotsByDay.get(day) ?? []
          const weekend = new Date(`${day}T00:00:00Z`).getUTCDay() % 6 === 0
          const closed = closedDescriptions.get(day)
          const dayName = formatDay(day, { weekday: 'long', day: 'numeric', month: 'long' })
          let text = 'No disponible'
          let color = stateColors.unavailable
          if (daySlots.length > 0) {
            text = `Citas disponibles ${daySlots.length}`
            color = stateColors.available
          } else if (closed !== undefined) {
            text = closed ? `Sin atención (${closed})` : 'Sin atención'
            color = stateColors.closed
          } else if (weekend) {
            text = 'Cerrado'
            color = stateColors.weekend
          }
          const content = (
            <>
              <Typography variant="body2" sx={{ fontWeight: 600, alignSelf: 'flex-end' }}>
                {Number(day.slice(8))}
              </Typography>
              <Typography variant="caption" sx={{ textAlign: 'center', ...hiddenOnPhones }}>
                {text}
              </Typography>
              {daySlots.length > 0 && (
                <Typography variant="caption" aria-hidden sx={{ display: { xs: 'block', sm: 'none' }, fontWeight: 600 }}>
                  {daySlots.length}
                </Typography>
              )}
            </>
          )
          const cellStyles = {
            display: 'flex',
            flexDirection: 'column',
            alignItems: 'center',
            gap: 0.5,
            minHeight: { xs: 48, sm: 72 },
            p: 0.5,
            border: 1,
            borderColor: 'divider',
            borderRadius: 1,
            bgcolor: color,
          } as const
          // Only a day with free slots opens the dialog; every other day is plain text.
          return daySlots.length > 0 ? (
            <ButtonBase
              key={day}
              aria-label={`${dayName}: ${text}`}
              onClick={() => setOpenDay(day)}
              sx={{ ...cellStyles, borderColor: 'success.main' }}
            >
              {content}
            </ButtonBase>
          ) : (
            <Box key={day} sx={cellStyles}>
              {content}
            </Box>
          )
        })}
      </Box>
      <Stack direction="row" spacing={2} useFlexGap sx={{ flexWrap: 'wrap' }}>
        {(
          [
            ['Citas disponibles', stateColors.available],
            ['Sin atención', stateColors.closed],
            ['Cerrado (fin de semana)', stateColors.weekend],
            ['No disponible', stateColors.unavailable],
          ] as const
        ).map(([label, color]) => (
          <Stack key={label} direction="row" spacing={1} sx={{ alignItems: 'center' }}>
            <Box sx={{ width: 16, height: 16, border: 1, borderColor: 'divider', borderRadius: 0.5, bgcolor: color }} />
            <Typography variant="body2">{label}</Typography>
          </Stack>
        ))}
      </Stack>
      <Typography variant="body2" color="text.secondary">
        Solo se agenda entre 24 horas y 1 hora antes de la cita.
      </Typography>
      {openDay && (
        <Dialog open onClose={() => setOpenDay(null)} aria-labelledby={titleId} fullWidth maxWidth="sm">
          <DialogTitle id={titleId}>Citas disponibles</DialogTitle>
          <DialogContent>
            <Typography sx={{ mb: 2, '&::first-letter': { textTransform: 'uppercase' } }}>
              {formatDay(openDay, { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })}
            </Typography>
            <AvailabilitySlotSelect
              state={{ status: 'success', availability: { ...state.availability, slots: openSlots } }}
              value={value}
              onChange={(slot) => {
                onChange(slot)
                setOpenDay(null)
              }}
              onRetry={onRetry}
            />
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setOpenDay(null)} sx={{ minHeight: 44 }}>
              Cerrar
            </Button>
          </DialogActions>
        </Dialog>
      )}
    </Stack>
  )
}

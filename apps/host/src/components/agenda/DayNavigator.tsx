import { Button, Stack } from '@mui/material'

interface DayNavigatorProps {
  /** Moves the agenda by a number of days: -1 for the previous day, 1 for the next. */
  onShift: (days: number) => void
  onToday: () => void
  /** True when the shown day is already today, so "Hoy" has nothing to do. */
  isToday: boolean
}

/** Buttons that move the agenda to the previous day, today or the next day. */
export default function DayNavigator({ onShift, onToday, isToday }: DayNavigatorProps) {
  return (
    <Stack direction="row" spacing={1} component="nav" aria-label="Cambiar el día de la agenda">
      <Button variant="outlined" onClick={() => onShift(-1)} aria-label="Día anterior" sx={{ minHeight: 44 }}>
        Anterior
      </Button>
      <Button variant="outlined" onClick={onToday} disabled={isToday} sx={{ minHeight: 44 }}>
        Hoy
      </Button>
      <Button variant="outlined" onClick={() => onShift(1)} aria-label="Día siguiente" sx={{ minHeight: 44 }}>
        Siguiente
      </Button>
    </Stack>
  )
}

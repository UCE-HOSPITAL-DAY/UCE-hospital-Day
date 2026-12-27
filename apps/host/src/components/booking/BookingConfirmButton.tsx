import { Alert, Button, Stack } from '@mui/material'
import type { BookingState } from '../../hooks/useBookAppointment'

export interface BookingConfirmButtonProps {
  state: BookingState
  ready: boolean
  onConfirm: () => void
}

export default function BookingConfirmButton({
  state,
  ready,
  onConfirm,
}: BookingConfirmButtonProps) {
  const submitting = state.status === 'submitting'

  return (
    <Stack spacing={2}>
      {state.status === 'error' && <Alert severity="error">{state.message}</Alert>}
      <Button
        variant="contained"
        size="large"
        disabled={!ready || submitting}
        onClick={onConfirm}
        sx={{ minHeight: 48 }}
      >
        {submitting ? 'Confirmando…' : 'Confirmar cita'}
      </Button>
    </Stack>
  )
}

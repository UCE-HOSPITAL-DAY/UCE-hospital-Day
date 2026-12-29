import { Alert, Button, Stack, Typography } from '@mui/material'
import { useNow } from '../../hooks/useNow'
import { usePayAppointment } from '../../hooks/usePayAppointment'
import { minutesLeft } from '../../utils/hold-time'
import { holdExpiredMessage } from './payment-errors'

export interface PaymentActionProps {
  appointmentId: string
  holdExpiresAt: string
}

export default function PaymentAction({ appointmentId, holdExpiresAt }: PaymentActionProps) {
  const { state, pay } = usePayAppointment()
  const now = useNow()
  const minutes = minutesLeft(holdExpiresAt, now)
  const holdEnded = minutes === 0 || (state.status === 'error' && state.holdExpired)

  if (holdEnded) return <Alert severity="error">{holdExpiredMessage}</Alert>

  const redirecting = state.status === 'redirecting'

  return (
    <Stack spacing={2}>
      <Typography>Te quedan {minutes} min para pagar.</Typography>
      {state.status === 'error' && <Alert severity="error">{state.message}</Alert>}
      <Button
        variant="contained"
        size="large"
        disabled={redirecting}
        onClick={() => void pay(appointmentId)}
        sx={{ minHeight: 48 }}
      >
        {redirecting ? 'Abriendo el pago…' : 'Pagar ahora'}
      </Button>
    </Stack>
  )
}

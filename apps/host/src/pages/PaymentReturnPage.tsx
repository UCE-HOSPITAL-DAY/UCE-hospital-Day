import { Alert, AlertTitle, Button, Stack, Typography } from '@mui/material'
import { Link as RouterLink } from 'react-router-dom'

export interface PaymentReturnPageProps {
  outcome: 'success' | 'cancel'
}

const messages = {
  success: {
    severity: 'success',
    title: 'Recibimos tu pago',
    detail:
      'Estamos confirmando tu cita, puede tardar unos segundos. Revisa su estado en "Mis citas".',
  },
  cancel: {
    severity: 'info',
    title: 'No completaste el pago',
    detail: 'No se hizo ningún cobro. Tu horario seguirá apartado hasta que venza el plazo de pago.',
  },
} as const

/** Where Stripe sends the patient back after the payment page (DP-233). */
export default function PaymentReturnPage({ outcome }: PaymentReturnPageProps) {
  const { severity, title, detail } = messages[outcome]

  return (
    <Stack spacing={3} sx={{ maxWidth: 640 }}>
      <Typography variant="h1">Pago de la cita</Typography>
      <Alert severity={severity}>
        <AlertTitle>{title}</AlertTitle>
        {detail}
      </Alert>
      <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 2 }}>
        <Button variant="contained" component={RouterLink} to="/appointments" sx={{ minHeight: 44 }}>
          Ver mis citas
        </Button>
        <Button variant="outlined" component={RouterLink} to="/patient" sx={{ minHeight: 44 }}>
          Agendar otra cita
        </Button>
      </Stack>
    </Stack>
  )
}

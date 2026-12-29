import { Alert, AlertTitle, Button, Stack, Typography } from '@mui/material'
import type { BookedAppointment, CareUnit, Professional } from '@uce/shared'
import { formatMinorAmount } from '../../utils/money-format'
import { formatSlotDay, formatSlotTime } from '../../utils/slot-format'
import PaymentAction from './PaymentAction'

export interface BookingOutcomeProps {
  appointment: BookedAppointment
  careUnit: CareUnit | null
  professional: Professional | null
  timeZone: string
  onBookAnother: () => void
}

function describeInstant(instant: string, timeZone: string): string {
  return `${formatSlotDay(instant, timeZone)}, ${formatSlotTime(instant, timeZone)}`
}

export default function BookingOutcome({
  appointment,
  careUnit,
  professional,
  timeZone,
  onBookAnother,
}: BookingOutcomeProps) {
  const { amountMinor, currency, holdExpiresAt } = appointment
  const requiresPayment = appointment.billingMode === 'SANDBOX_PAYMENT_REQUIRED'

  return (
    <Stack spacing={3} sx={{ maxWidth: 640 }}>
      {requiresPayment ? (
        <Alert severity="warning">
          <AlertTitle>Reserva pendiente de pago</AlertTitle>
          {amountMinor !== undefined && currency && (
            <Typography>Total a pagar: {formatMinorAmount(amountMinor, currency)}.</Typography>
          )}
          {holdExpiresAt && (
            <Typography>
              Tu horario queda apartado hasta {describeInstant(holdExpiresAt, timeZone)}.
            </Typography>
          )}
        </Alert>
      ) : (
        <Alert severity="success">
          <AlertTitle>Cita confirmada</AlertTitle>
          <Typography>Sin costo: verificamos que eres estudiante activo de la UCE.</Typography>
        </Alert>
      )}
      {requiresPayment && holdExpiresAt && (
        <PaymentAction appointmentId={appointment.appointmentId} holdExpiresAt={holdExpiresAt} />
      )}
      <Stack component="dl" spacing={1} sx={{ m: 0 }}>
        <Typography component="dt" variant="body2" sx={{ color: 'text.secondary' }}>
          Unidad
        </Typography>
        <Typography component="dd" sx={{ m: 0, fontWeight: 600 }}>
          {careUnit?.name}
        </Typography>
        <Typography component="dt" variant="body2" sx={{ color: 'text.secondary' }}>
          Profesional
        </Typography>
        <Typography component="dd" sx={{ m: 0, fontWeight: 600 }}>
          {professional?.displayName}
        </Typography>
        <Typography component="dt" variant="body2" sx={{ color: 'text.secondary' }}>
          Horario
        </Typography>
        <Typography component="dd" sx={{ m: 0, fontWeight: 600 }}>
          {describeInstant(appointment.start, timeZone)} a {formatSlotTime(appointment.end, timeZone)}
        </Typography>
      </Stack>
      <Button
        variant="outlined"
        onClick={onBookAnother}
        sx={{ alignSelf: 'flex-start', minHeight: 44 }}
      >
        Agendar otra cita
      </Button>
    </Stack>
  )
}

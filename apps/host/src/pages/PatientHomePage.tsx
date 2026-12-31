import { useState } from 'react'
import { Box, Stack, Typography } from '@mui/material'
import IndicatorCard from '../components/admin/IndicatorCard'
import NextAppointmentCard from '../components/appointments/NextAppointmentCard'
import NoticeBanner from '../components/ui/NoticeBanner'
import QuickAccessCard from '../components/ui/QuickAccessCard'
import { EmptyState, ErrorState, LoadingState } from '../components/ui/RequestStates'
import {
  homeNotices,
  homeSubtitle,
  noUpcomingMessage,
  quickAccess,
  quotaCaption,
  quotaLabel,
} from '../config/patientHome'
import { useAppointmentNames } from '../hooks/useAppointmentNames'
import { usePersonalAppointments } from '../hooks/usePersonalAppointments'
import { useSession } from '../hooks/useSession'
import { activeAppointmentLimit, activeAppointments, nextAppointment } from '../utils/appointment-summary'

export default function PatientHomePage() {
  const { user } = useSession()
  const [state, , retry] = usePersonalAppointments(0)
  const [now] = useState(() => new Date())
  const appointments = state.status === 'success' ? state.history.items : []
  const next = nextAppointment(appointments, now)
  const names = useAppointmentNames(next?.careUnitId, next?.professionalId)

  return (
    <Stack spacing={3} sx={{ maxWidth: 1120 }}>
      <Box>
        <Typography variant="h1">{user ? `Hola, ${user.fullName}` : 'Hola'}</Typography>
        <Typography color="text.secondary">{homeSubtitle}</Typography>
      </Box>
      <Box
        sx={{
          display: 'grid',
          gap: 2,
          gridTemplateColumns: { xs: 'minmax(0, 1fr)', md: 'repeat(3, minmax(0, 1fr))' },
        }}
      >
        {homeNotices.map(({ kicker, title, text, action }) => (
          <NoticeBanner key={title} kicker={kicker} title={title} action={action}>
            {text}
          </NoticeBanner>
        ))}
      </Box>
      <Box
        sx={{
          display: 'grid',
          gap: 2,
          gridTemplateColumns: { xs: 'minmax(0, 1fr)', sm: 'repeat(3, minmax(0, 1fr))' },
        }}
      >
        {quickAccess.map(({ label, icon, to }) => (
          <QuickAccessCard key={label} label={label} icon={icon} to={to} />
        ))}
      </Box>
      {state.status === 'loading' && <LoadingState label="Cargando tus citas…" />}
      {state.status === 'error' && <ErrorState message={state.message} onRetry={retry} />}
      {state.status === 'success' && (
        <Box
          sx={{
            display: 'grid',
            gap: 2,
            alignItems: 'start',
            gridTemplateColumns: { xs: 'minmax(0, 1fr)', md: 'minmax(0, 2fr) minmax(0, 1fr)' },
          }}
        >
          {next ? <NextAppointmentCard appointment={next} names={names} /> : <EmptyState message={noUpcomingMessage} />}
          <IndicatorCard
            label={quotaLabel}
            value={`${activeAppointments(appointments, now).length} de ${activeAppointmentLimit}`}
            caption={quotaCaption}
          />
        </Box>
      )}
    </Stack>
  )
}
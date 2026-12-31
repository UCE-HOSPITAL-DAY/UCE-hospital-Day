import { useState } from 'react'
import { Alert, Card, CardContent, Stack, Typography } from '@mui/material'
import AgendaSummary from '../components/agenda/AgendaSummary'
import AgendaTable from '../components/agenda/AgendaTable'
import DayNavigator from '../components/agenda/DayNavigator'
import { EmptyState, ErrorState, LoadingState } from '../components/ui/RequestStates'
import { clinicTimeZone } from '../config/appointments'
import { useProfessionalAgenda } from '../hooks/useProfessionalAgenda'
import { formatAgendaDay, shiftDay, todayIn } from '../utils/agenda-day'
import { summarizeAgenda } from '../utils/agenda-summary'

export default function ProfessionalPage() {
  const [day, setDay] = useState(() => todayIn(clinicTimeZone))
  const { state, retry, replace } = useProfessionalAgenda(day)
  const today = todayIn(clinicTimeZone)

  return (
    <Stack spacing={3} sx={{ maxWidth: 1120 }}>
      <div>
        <Typography variant="h1">Agenda diaria</Typography>
        <Typography color="text.secondary">Consulta las citas asignadas y registra su asistencia.</Typography>
      </div>
      <Card variant="outlined">
        <CardContent>
          <Stack spacing={2}>
            <Stack
              direction={{ xs: 'column', sm: 'row' }}
              spacing={2}
              sx={{ justifyContent: 'space-between', alignItems: { sm: 'center' } }}
            >
              <Typography variant="h2" component="h2" sx={{ fontSize: '1.25rem' }}>
                {formatAgendaDay(day)}
              </Typography>
              <DayNavigator
                onShift={(days) => setDay((current) => shiftDay(current, days))}
                onToday={() => setDay(today)}
                isToday={day === today}
              />
            </Stack>
            {state.status === 'loading' && <LoadingState label="Cargando la agenda…" />}
            {state.status === 'error' && <ErrorState message={state.message} onRetry={retry} />}
            {state.status === 'success' && <AgendaSummary summary={summarizeAgenda(state.appointments)} />}
            {state.status === 'success' && state.appointments.length === 0 && (
              <EmptyState message="No tienes citas asignadas para este día." />
            )}
            {state.status === 'success' && state.appointments.length > 0 && (
              <AgendaTable appointments={state.appointments} onRecorded={replace} />
            )}
          </Stack>
        </CardContent>
      </Card>
      <Alert severity="info">El profesional solo puede consultar y actualizar las citas que tiene asignadas.</Alert>
    </Stack>
  )
}

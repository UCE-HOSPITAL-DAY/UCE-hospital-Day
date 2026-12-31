import { useId, useState } from 'react'
import { Box, Pagination, Stack, Tab, Tabs, Typography } from '@mui/material'
import AppointmentHistoryList from '../components/appointments/AppointmentHistoryList'
import { EmptyState, ErrorState, LoadingState } from '../components/ui/RequestStates'
import { clinicTimeZone, historyPageSize } from '../config/appointments'
import { useNow } from '../hooks/useNow'
import { usePersonalAppointments } from '../hooks/usePersonalAppointments'
import { activeAppointments } from '../utils/appointment-summary'
import { pageButtonLabel } from '../utils/pagination-labels'

const tabs = [
  { value: 'upcoming', label: 'Próximas', emptyMessage: 'No tienes citas próximas.' },
  { value: 'history', label: 'Historial', emptyMessage: 'Todavía no tienes citas en el historial.' },
] as const

type TabValue = (typeof tabs)[number]['value']

export default function MyAppointmentsPage() {
  const id = useId()
  const now = useNow()
  const [tab, setTab] = useState<TabValue>('upcoming')
  // Zero-based, like the API; the pagination control counts from 1.
  const [page, setPage] = useState(0)
  const [state, totalItems, retry] = usePersonalAppointments(page)
  const pageCount = Math.ceil(totalItems / historyPageSize)

  // The API has no filter by status, so each tab shows its part of the loaded page.
  const items = state.status === 'success' ? state.history.items : []
  const upcoming = activeAppointments(items, now)
  const appointments = {
    upcoming,
    history: items.filter((appointment) => !upcoming.includes(appointment)),
  }

  const requestState = (
    <>
      {state.status === 'loading' && <LoadingState label="Cargando tus citas…" />}
      {state.status === 'error' && <ErrorState message={state.message} onRetry={retry} />}
    </>
  )

  return (
    <Stack spacing={3} sx={{ maxWidth: 1120 }}>
      <Typography variant="h1">Mis citas</Typography>
      {totalItems === 0 && requestState}
      {totalItems === 0 && state.status === 'success' && <EmptyState message="Todavía no tienes citas." />}
      {totalItems > 0 && (
        <Tabs value={tab} onChange={(_event, value: TabValue) => setTab(value)} aria-label="Tus citas">
          {tabs.map(({ value, label }) => (
            <Tab
              key={value}
              value={value}
              label={label}
              id={`${id}-tab-${value}`}
              aria-controls={`${id}-panel-${value}`}
            />
          ))}
        </Tabs>
      )}
      {totalItems > 0 &&
        tabs.map(({ value, emptyMessage }) => (
          <Box
            key={value}
            role="tabpanel"
            id={`${id}-panel-${value}`}
            aria-labelledby={`${id}-tab-${value}`}
            hidden={tab !== value}
          >
            {tab === value && (
              <>
                {requestState}
                {state.status === 'success' && appointments[value].length === 0 && (
                  <EmptyState
                    message={pageCount > 1 ? 'No hay citas de esta pestaña en esta página.' : emptyMessage}
                  />
                )}
                {appointments[value].length > 0 && (
                  <AppointmentHistoryList
                    appointments={appointments[value]}
                    timeZone={clinicTimeZone}
                    now={now}
                    onCancelled={retry}
                    onRescheduled={retry}
                  />
                )}
              </>
            )}
          </Box>
        ))}
      {pageCount > 1 && (
        <Pagination
          aria-label="Páginas de citas"
          count={pageCount}
          page={page + 1}
          onChange={(_event, value) => setPage(value - 1)}
          getItemAriaLabel={pageButtonLabel}
        />
      )}
    </Stack>
  )
}

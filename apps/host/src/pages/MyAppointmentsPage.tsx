import { useState } from 'react'
import { Pagination, Stack, Typography } from '@mui/material'
import AppointmentHistoryList from '../components/appointments/AppointmentHistoryList'
import { EmptyState, ErrorState, LoadingState } from '../components/ui/RequestStates'
import { clinicTimeZone, historyPageSize } from '../config/appointments'
import { usePersonalAppointments } from '../hooks/usePersonalAppointments'

/** Spanish names of the pagination buttons, read by screen readers. */
function pageButtonLabel(type: string, page: number | null, selected: boolean): string {
  if (type === 'previous') return 'Página anterior'
  if (type === 'next') return 'Página siguiente'
  return selected ? `Página ${page}, actual` : `Ir a la página ${page}`
}

export default function MyAppointmentsPage() {
  // Zero-based, like the API; the pagination control counts from 1.
  const [page, setPage] = useState(0)
  const [state, totalItems, retry] = usePersonalAppointments(page)
  const pageCount = Math.ceil(totalItems / historyPageSize)

  return (
    <Stack spacing={3} sx={{ maxWidth: 1120 }}>
      <Typography variant="h1">Mis citas</Typography>
      {state.status === 'loading' && <LoadingState label="Cargando tus citas…" />}
      {state.status === 'error' && <ErrorState message={state.message} onRetry={retry} />}
      {state.status === 'success' && state.history.totalItems === 0 && (
        <EmptyState message="Todavía no tienes citas." />
      )}
      {state.status === 'success' && state.history.totalItems > 0 && (
        <AppointmentHistoryList
          appointments={state.history.items}
          timeZone={clinicTimeZone}
          onCancelled={retry}
          onRescheduled={retry}
        />
      )}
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
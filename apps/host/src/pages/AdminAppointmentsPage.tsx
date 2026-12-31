import { useState } from 'react'
import type { ReactNode } from 'react'
import { Box, Pagination, Stack, TextField, Typography } from '@mui/material'
import type { AdminAppointment, AdminAppointmentFilter, AppointmentStatus } from '@uce/shared'
import AdminAppointmentsTable from '../components/admin/AdminAppointmentsTable'
import AdminCancelDialog from '../components/admin/AdminCancelDialog'
import { EmptyState, ErrorState, LoadingState } from '../components/ui/RequestStates'
import { adminAppointmentPageSize } from '../config/appointments'
import { appointmentStatusPresentation } from '../config/appointmentStatus'
import { useAdminAppointments } from '../hooks/useAdminAppointments'
import { useAdminCatalogOptions } from '../hooks/useAdminCatalogOptions'
import { pageButtonLabel } from '../utils/pagination-labels'

const statuses = Object.keys(appointmentStatusPresentation) as AppointmentStatus[]

export default function AdminAppointmentsPage() {
  const [filter, setFilter] = useState<AdminAppointmentFilter>({})
  // Zero-based, like the API; the pagination control counts from 1.
  const [page, setPage] = useState(0)
  const [cancelling, setCancelling] = useState<AdminAppointment | null>(null)
  const [state, retry] = useAdminAppointments(filter, page)
  const [options, retryOptions] = useAdminCatalogOptions()

  /** Changes one filter (an empty value removes it) and goes back to the first page. */
  function changeFilter(field: keyof AdminAppointmentFilter, value: string) {
    setFilter((current) => ({ ...current, [field]: value || undefined }))
    setPage(0)
  }

  const units = options.status === 'success' ? options.units : []
  const professionals = options.status === 'success' ? options.professionals : []
  const pageCount = state.status === 'success' ? Math.ceil(state.appointments.totalItems / adminAppointmentPageSize) : 0

  // The table needs both answers: without the catalog it could not show the names.
  let list: ReactNode
  if (options.status === 'error') {
    list = <ErrorState message={options.message} onRetry={retryOptions} />
  } else if (state.status === 'error') {
    list = <ErrorState message={state.message} onRetry={retry} />
  } else if (state.status === 'loading' || options.status === 'loading') {
    list = <LoadingState label="Cargando citas…" />
  } else if (state.appointments.totalItems === 0) {
    list = <EmptyState message="No hay citas con estos filtros." />
  } else {
    list = (
      <AdminAppointmentsTable
        items={state.appointments.items}
        unitNames={Object.fromEntries(units.map((unit) => [unit.id, unit.name]))}
        professionalNames={Object.fromEntries(professionals.map((professional) => [professional.id, professional.displayName]))}
        onCancel={setCancelling}
      />
    )
  }

  return (
    <Stack spacing={3} sx={{ maxWidth: 1120 }}>
      <Box>
        <Typography variant="h1">Citas</Typography>
        <Typography color="text.secondary">
          Busca las citas y cancela las que el hospital no puede atender, por ejemplo si el médico no llegó.
        </Typography>
      </Box>
      <Box
        sx={{
          display: 'grid',
          gap: 2,
          gridTemplateColumns: { xs: 'minmax(0, 1fr)', sm: 'repeat(4, minmax(0, 1fr))' },
        }}
      >
        <TextField
          select
          slotProps={{ select: { native: true }, inputLabel: { shrink: true } }}
          label="Servicio"
          value={filter.careUnitId ?? ''}
          onChange={(event) => changeFilter('careUnitId', event.target.value)}
        >
          <option value="">Todos</option>
          {units.map((unit) => (
            <option key={unit.id} value={unit.id}>
              {unit.name}
            </option>
          ))}
        </TextField>
        <TextField
          select
          slotProps={{ select: { native: true }, inputLabel: { shrink: true } }}
          label="Profesional"
          value={filter.professionalId ?? ''}
          onChange={(event) => changeFilter('professionalId', event.target.value)}
        >
          <option value="">Todos</option>
          {professionals.map((professional) => (
            <option key={professional.id} value={professional.id}>
              {professional.displayName}
            </option>
          ))}
        </TextField>
        <TextField
          label="Fecha"
          type="date"
          value={filter.date ?? ''}
          onChange={(event) => changeFilter('date', event.target.value)}
          slotProps={{ inputLabel: { shrink: true } }}
        />
        <TextField
          select
          slotProps={{ select: { native: true }, inputLabel: { shrink: true } }}
          label="Estado"
          value={filter.status ?? ''}
          onChange={(event) => changeFilter('status', event.target.value)}
        >
          <option value="">Todos</option>
          {statuses.map((status) => (
            <option key={status} value={status}>
              {appointmentStatusPresentation[status].label}
            </option>
          ))}
        </TextField>
      </Box>
      {list}
      {pageCount > 1 && (
        <Pagination
          aria-label="Páginas de citas"
          count={pageCount}
          page={page + 1}
          onChange={(_event, value) => setPage(value - 1)}
          getItemAriaLabel={pageButtonLabel}
        />
      )}
      {cancelling && <AdminCancelDialog item={cancelling} onClose={() => setCancelling(null)} onCancelled={retry} />}
    </Stack>
  )
}

import { useState } from 'react'
import type { ReactNode } from 'react'
import { Box, Pagination, Stack, Typography } from '@mui/material'
import type { AdminProfessional } from '@uce/shared'
import ProfessionalEditDialog from '../components/admin/ProfessionalEditDialog'
import ProfessionalsTable from '../components/admin/ProfessionalsTable'
import { EmptyState, ErrorState, LoadingState } from '../components/ui/RequestStates'
import { professionalPageSize } from '../config/professionals'
import { useActiveCareUnits } from '../hooks/useActiveCareUnits'
import { useAdminProfessionals } from '../hooks/useAdminProfessionals'
import { pageButtonLabel } from '../utils/pagination-labels'

export default function AdminProfessionalsPage() {
  // Zero-based, like the API; the pagination control counts from 1.
  const [page, setPage] = useState(0)
  const [editing, setEditing] = useState<AdminProfessional | null>(null)
  const [state, totalItems, retry] = useAdminProfessionals(page)
  const [unitsState, retryUnits] = useActiveCareUnits()
  const pageCount = Math.ceil(totalItems / professionalPageSize)

  // The table needs both answers: without the units it would call every unit "inactive".
  let list: ReactNode
  if (unitsState.status === 'error') {
    list = <ErrorState message={`Unidades: ${unitsState.message}`} onRetry={retryUnits} />
  } else if (state.status === 'error') {
    list = <ErrorState message={state.message} onRetry={retry} />
  } else if (state.status === 'loading' || unitsState.status === 'loading') {
    list = <LoadingState label="Cargando profesionales…" />
  } else if (state.professionals.totalItems === 0) {
    list = <EmptyState message="Todavía no hay profesionales." />
  } else {
    const unitNames = Object.fromEntries(unitsState.units.map((unit) => [unit.id, unit.name]))
    list = <ProfessionalsTable professionals={state.professionals.items} unitNames={unitNames} onEdit={setEditing} />
  }

  return (
    <Stack spacing={3} sx={{ maxWidth: 1120 }}>
      <Box>
        <Typography variant="h1">Profesionales</Typography>
        <Typography color="text.secondary">Unidad y estado de quienes atienden las citas</Typography>
      </Box>
      {list}
      {pageCount > 1 && (
        <Pagination
          aria-label="Páginas de profesionales"
          count={pageCount}
          page={page + 1}
          onChange={(_event, value) => setPage(value - 1)}
          getItemAriaLabel={pageButtonLabel}
        />
      )}
      {editing && unitsState.status === 'success' && (
        <ProfessionalEditDialog
          professional={editing}
          units={unitsState.units}
          onClose={() => setEditing(null)}
          onSaved={retry}
        />
      )}
    </Stack>
  )
}

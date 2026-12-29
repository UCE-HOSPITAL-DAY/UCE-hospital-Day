import { useState } from 'react'
import { Box, Button, Pagination, Stack, Typography } from '@mui/material'
import { Link as RouterLink } from 'react-router-dom'
import type { AdminCareUnit } from '@uce/shared'
import CareUnitEditDialog from '../components/admin/CareUnitEditDialog'
import CareUnitsTable from '../components/admin/CareUnitsTable'
import { EmptyState, ErrorState, LoadingState } from '../components/ui/RequestStates'
import { careUnitPageSize } from '../config/careUnits'
import { useAdminCareUnits } from '../hooks/useAdminCareUnits'
import { pageButtonLabel } from '../utils/pagination-labels'

export default function AdminCareUnitsPage() {
  // Zero-based, like the API; the pagination control counts from 1.
  const [page, setPage] = useState(0)
  const [editing, setEditing] = useState<AdminCareUnit | null>(null)
  const [state, totalItems, retry] = useAdminCareUnits(page)
  const pageCount = Math.ceil(totalItems / careUnitPageSize)

  return (
    <Stack spacing={3} sx={{ maxWidth: 1120 }}>
      <Box>
        <Typography variant="h1">Unidades de atención</Typography>
        <Typography color="text.secondary">Servicios, estado y tarifa sintética en dólares</Typography>
      </Box>
      <Button
        component={RouterLink}
        to="/admin/professionals"
        variant="outlined"
        sx={{ alignSelf: 'flex-start', minHeight: 44 }}
      >
        Administrar profesionales
      </Button>
      {state.status === 'loading' && <LoadingState label="Cargando unidades…" />}
      {state.status === 'error' && <ErrorState message={state.message} onRetry={retry} />}
      {state.status === 'success' && state.units.totalItems === 0 && (
        <EmptyState message="Todavía no hay unidades de atención." />
      )}
      {state.status === 'success' && state.units.totalItems > 0 && (
        <>
          <CareUnitsTable units={state.units.items} onEdit={setEditing} />
          <Typography variant="body2" color="text.secondary">
            Las tarifas son sintéticas, de prueba: no son precios oficiales.
          </Typography>
        </>
      )}
      {pageCount > 1 && (
        <Pagination
          aria-label="Páginas de unidades"
          count={pageCount}
          page={page + 1}
          onChange={(_event, value) => setPage(value - 1)}
          getItemAriaLabel={pageButtonLabel}
        />
      )}
      {editing && <CareUnitEditDialog unit={editing} onClose={() => setEditing(null)} onSaved={retry} />}
    </Stack>
  )
}

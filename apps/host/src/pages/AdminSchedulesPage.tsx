import { useState } from 'react'
import type { ReactNode } from 'react'
import { Box, Button, Stack, Typography } from '@mui/material'
import { Link as RouterLink, useParams } from 'react-router-dom'
import type { ScheduleBlock } from '@uce/shared'
import ScheduleDialog from '../components/admin/ScheduleDialog'
import SchedulesTable from '../components/admin/SchedulesTable'
import { EmptyState, ErrorState, LoadingState } from '../components/ui/RequestStates'
import { useProfessionalSchedules } from '../hooks/useProfessionalSchedules'

export default function AdminSchedulesPage() {
  const { professionalId = '' } = useParams()
  const [dialog, setDialog] = useState<ScheduleBlock | 'new' | null>(null)
  const [state, retry] = useProfessionalSchedules(professionalId)

  let list: ReactNode
  if (state.status === 'loading') {
    list = <LoadingState label="Cargando horarios…" />
  } else if (state.status === 'error') {
    list = <ErrorState message={state.message} onRetry={retry} />
  } else if (state.schedules.length === 0) {
    list = <EmptyState message="Este profesional todavía no tiene horarios." />
  } else {
    list = <SchedulesTable schedules={state.schedules} onEdit={setDialog} />
  }

  return (
    <Stack spacing={3} sx={{ maxWidth: 1120 }}>
      <Box>
        <Typography variant="h1">Horarios</Typography>
        <Typography color="text.secondary">Bloques semanales de atención, de lunes a viernes</Typography>
      </Box>
      <Stack direction="row" spacing={2} useFlexGap sx={{ flexWrap: 'wrap' }}>
        <Button component={RouterLink} to="/admin/professionals" variant="outlined" sx={{ minHeight: 44 }}>
          Volver a profesionales
        </Button>
        <Button variant="contained" onClick={() => setDialog('new')} sx={{ minHeight: 44 }}>
          Agregar bloque
        </Button>
      </Stack>
      {list}
      {dialog && (
        <ScheduleDialog
          professionalId={professionalId}
          block={dialog === 'new' ? null : dialog}
          onClose={() => setDialog(null)}
          onSaved={retry}
        />
      )}
    </Stack>
  )
}

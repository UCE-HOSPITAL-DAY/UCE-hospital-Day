import { Box } from '@mui/material'
import type { AgendaSummary as Summary } from '../../utils/agenda-summary'
import IndicatorCard from '../admin/IndicatorCard'

interface AgendaSummaryProps {
  summary: Summary
}

/** The four tiles of the agenda day: appointments, attended, pending and no-show. */
export default function AgendaSummary({ summary }: AgendaSummaryProps) {
  const tiles = [
    { label: 'Citas', value: summary.total, caption: 'Asignadas para este día' },
    { label: 'Atendidas', value: summary.attended, caption: 'Con asistencia registrada' },
    { label: 'Pendientes', value: summary.pending, caption: 'Por registrar asistencia' },
    { label: 'No asistió', value: summary.noShow, caption: 'Con ausencia registrada' },
  ]

  return (
    <Box
      component="section"
      aria-label="Resumen del día"
      sx={{
        display: 'grid',
        gap: 2,
        gridTemplateColumns: { xs: 'repeat(2, minmax(0, 1fr))', md: 'repeat(4, minmax(0, 1fr))' },
      }}
    >
      {tiles.map(({ label, value, caption }) => (
        <IndicatorCard key={label} label={label} value={String(value)} caption={caption} />
      ))}
    </Box>
  )
}

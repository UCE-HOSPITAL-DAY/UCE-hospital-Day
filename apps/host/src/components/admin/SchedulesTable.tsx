import {
  Button,
  Chip,
  Paper,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material'
import type { ScheduleBlock } from '@uce/shared'
import { scheduleDayLabels } from '../../config/schedules'

interface SchedulesTableProps {
  schedules: ScheduleBlock[]
  onEdit: (block: ScheduleBlock) => void
}

export default function SchedulesTable({ schedules, onEdit }: SchedulesTableProps) {
  return (
    // On small screens the table scrolls inside its box instead of widening the page.
    <TableContainer component={Paper} variant="outlined" sx={{ overflowX: 'auto' }}>
      <Table aria-label="Horarios" sx={{ minWidth: 480 }}>
        <TableHead>
          <TableRow>
            <TableCell>Día</TableCell>
            <TableCell>Inicio</TableCell>
            <TableCell>Fin</TableCell>
            <TableCell>Estado</TableCell>
            <TableCell align="right">Acciones</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {schedules.map((block) => (
            <TableRow key={block.id}>
              <TableCell>
                <Typography sx={{ fontWeight: 600 }}>{scheduleDayLabels[block.day]}</Typography>
              </TableCell>
              <TableCell>{block.start}</TableCell>
              <TableCell>{block.end}</TableCell>
              <TableCell>
                <Chip
                  size="small"
                  label={block.active ? 'Activo' : 'Inactivo'}
                  color={block.active ? 'success' : 'default'}
                />
              </TableCell>
              <TableCell align="right">
                <Button
                  variant="outlined"
                  size="small"
                  aria-label={`Editar bloque del ${scheduleDayLabels[block.day]} de ${block.start} a ${block.end}`}
                  onClick={() => onEdit(block)}
                  sx={{ minHeight: 44 }}
                >
                  Editar
                </Button>
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </TableContainer>
  )
}

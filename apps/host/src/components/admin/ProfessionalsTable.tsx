import {
  Button,
  Chip,
  Paper,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material'
import { Link as RouterLink } from 'react-router-dom'
import type { AdminProfessional } from '@uce/shared'

interface ProfessionalsTableProps {
  professionals: AdminProfessional[]
  /** Name of each active care unit by id: a professional whose unit is not here belongs to an inactive one. */
  unitNames: Record<string, string>
  onEdit: (professional: AdminProfessional) => void
}

export default function ProfessionalsTable({ professionals, unitNames, onEdit }: ProfessionalsTableProps) {
  return (
    // On small screens the table scrolls inside its box instead of widening the page.
    <TableContainer component={Paper} variant="outlined" sx={{ overflowX: 'auto' }}>
      <Table aria-label="Profesionales" sx={{ minWidth: 640 }}>
        <TableHead>
          <TableRow>
            <TableCell>Profesional</TableCell>
            <TableCell>Unidad</TableCell>
            <TableCell>Estado</TableCell>
            <TableCell align="right">Acciones</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {professionals.map((professional) => (
            <TableRow key={professional.id}>
              <TableCell>
                <Typography sx={{ fontWeight: 600 }}>{professional.displayName}</Typography>
              </TableCell>
              <TableCell>{unitNames[professional.careUnitId] ?? 'Unidad inactiva'}</TableCell>
              <TableCell>
                <Chip
                  size="small"
                  label={professional.active ? 'Activo' : 'Inactivo'}
                  color={professional.active ? 'success' : 'default'}
                />
              </TableCell>
              <TableCell align="right">
                <Stack direction="row" spacing={1} sx={{ justifyContent: 'flex-end' }}>
                  <Button
                    component={RouterLink}
                    to={`/admin/professionals/${encodeURIComponent(professional.id)}/schedules`}
                    variant="outlined"
                    size="small"
                    aria-label={`Horarios de ${professional.displayName}`}
                    sx={{ minHeight: 44 }}
                  >
                    Horarios
                  </Button>
                  <Button
                    variant="outlined"
                    size="small"
                    aria-label={`Editar ${professional.displayName}`}
                    onClick={() => onEdit(professional)}
                    sx={{ minHeight: 44 }}
                  >
                    Editar
                  </Button>
                </Stack>
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </TableContainer>
  )
}

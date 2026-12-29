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
import type { AdminCareUnit } from '@uce/shared'
import { formatMinorAmount } from '../../utils/money-format'

interface CareUnitsTableProps {
  units: AdminCareUnit[]
  onEdit: (unit: AdminCareUnit) => void
}

export default function CareUnitsTable({ units, onEdit }: CareUnitsTableProps) {
  return (
    // On small screens the table scrolls inside its box instead of widening the page.
    <TableContainer component={Paper} variant="outlined" sx={{ overflowX: 'auto' }}>
      <Table aria-label="Unidades de atención" sx={{ minWidth: 640 }}>
        <TableHead>
          <TableRow>
            <TableCell>Unidad</TableCell>
            <TableCell>Tipo</TableCell>
            <TableCell>Tarifa (USD)</TableCell>
            <TableCell>Estado</TableCell>
            <TableCell align="right">Acciones</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {units.map((unit) => (
            <TableRow key={unit.id}>
              <TableCell>
                <Typography sx={{ fontWeight: 600 }}>{unit.name}</Typography>
                <Typography variant="body2" color="text.secondary">
                  {unit.description}
                </Typography>
              </TableCell>
              <TableCell>{unit.type}</TableCell>
              <TableCell>
                {unit.tariff ? formatMinorAmount(unit.tariff.amountMinor, unit.tariff.currency) : 'Sin tarifa configurada'}
              </TableCell>
              <TableCell>
                <Chip
                  size="small"
                  label={unit.active ? 'Activa' : 'Inactiva'}
                  color={unit.active ? 'success' : 'default'}
                />
              </TableCell>
              <TableCell align="right">
                <Button
                  variant="outlined"
                  size="small"
                  aria-label={`Editar ${unit.name}`}
                  onClick={() => onEdit(unit)}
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

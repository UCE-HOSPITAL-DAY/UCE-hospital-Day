import { Paper, Table, TableBody, TableCell, TableContainer, TableHead, TableRow } from '@mui/material'
import type { AdminAppointmentRow } from '../../config/adminDemo'
import StatusBadge from '../ui/StatusBadge'

interface AppointmentsTableProps {
  label: string
  rows: AdminAppointmentRow[]
}

export default function AppointmentsTable({ label, rows }: AppointmentsTableProps) {
  return (
    // On small screens the table scrolls inside its box instead of widening the page.
    <TableContainer component={Paper} variant="outlined" sx={{ overflowX: 'auto' }}>
      <Table aria-label={label} sx={{ minWidth: 480 }}>
        <TableHead>
          <TableRow>
            <TableCell>Paciente</TableCell>
            <TableCell>Servicio</TableCell>
            <TableCell>Hora</TableCell>
            <TableCell>Estado</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {rows.map((row) => (
            <TableRow key={row.id}>
              <TableCell>{row.patient}</TableCell>
              <TableCell>{row.service}</TableCell>
              <TableCell>{row.time}</TableCell>
              <TableCell>
                <StatusBadge status={row.status} />
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </TableContainer>
  )
}

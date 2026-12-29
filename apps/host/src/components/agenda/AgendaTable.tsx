import type { ReactNode } from 'react'
import { Stack, Table, TableBody, TableCell, TableContainer, TableHead, TableRow, Typography } from '@mui/material'
import type { AppointmentSummary } from '@uce/shared'
import { clinicTimeZone } from '../../config/appointments'
import { formatSlotTime } from '../../utils/slot-format'
import StatusBadge from '../ui/StatusBadge'
import AttendanceAction from './AttendanceAction'

interface AgendaTableProps {
  appointments: AppointmentSummary[]
  onRecorded: (appointment: AppointmentSummary) => void
}

interface Column {
  header: string
  cell: (appointment: AppointmentSummary) => ReactNode
}

/** One table of the day's appointments, ordered by start time as the backend returns them. */
export default function AgendaTable({ appointments, onRecorded }: AgendaTableProps) {
  // Every column lives here, so adding one (for example the patient) is one more entry.
  const columns: Column[] = [
    {
      header: 'Hora',
      cell: (appointment) =>
        `${formatSlotTime(appointment.start, clinicTimeZone)} – ${formatSlotTime(appointment.end, clinicTimeZone)}`,
    },
    { header: 'Estado', cell: (appointment) => <StatusBadge status={appointment.status} /> },
    {
      header: 'Acción',
      cell: (appointment) =>
        appointment.status === 'CONFIRMED' ? (
          <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap' }}>
            <AttendanceAction appointment={appointment} outcome="ATTENDED" onRecorded={onRecorded} />
            <AttendanceAction appointment={appointment} outcome="NO_SHOW" onRecorded={onRecorded} />
          </Stack>
        ) : (
          <Typography variant="body2" color="text.secondary">
            Sin acciones
          </Typography>
        ),
    },
  ]

  return (
    <TableContainer>
      <Table aria-label="Citas del día">
        <TableHead>
          <TableRow>
            {columns.map((column) => (
              <TableCell key={column.header} sx={{ fontWeight: 600, textTransform: 'uppercase' }}>
                {column.header}
              </TableCell>
            ))}
          </TableRow>
        </TableHead>
        <TableBody>
          {appointments.map((appointment) => (
            <TableRow key={appointment.appointmentId}>
              {columns.map((column) => (
                <TableCell key={column.header}>{column.cell(appointment)}</TableCell>
              ))}
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </TableContainer>
  )
}

import { Button, Paper, Table, TableBody, TableCell, TableContainer, TableHead, TableRow, Typography } from '@mui/material'
import type { AdminAppointment } from '@uce/shared'
import { clinicTimeZone } from '../../config/appointments'
import { formatSlotDate, formatSlotTime } from '../../utils/slot-format'
import StatusBadge from '../ui/StatusBadge'

interface AdminAppointmentsTableProps {
  items: AdminAppointment[]
  unitNames: Record<string, string>
  professionalNames: Record<string, string>
  onCancel: (item: AdminAppointment) => void
}

export default function AdminAppointmentsTable({
  items,
  unitNames,
  professionalNames,
  onCancel,
}: AdminAppointmentsTableProps) {
  return (
    // On small screens the table scrolls inside its box instead of widening the page.
    <TableContainer component={Paper} variant="outlined" sx={{ overflowX: 'auto' }}>
      <Table aria-label="Citas" sx={{ minWidth: 760 }}>
        <TableHead>
          <TableRow>
            <TableCell>Fecha y hora</TableCell>
            <TableCell>Paciente</TableCell>
            <TableCell>Servicio</TableCell>
            <TableCell>Profesional</TableCell>
            <TableCell>Estado</TableCell>
            <TableCell align="right">Acciones</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {items.map((item) => {
            const { appointment } = item
            // The backend accepts the cancellation only while the appointment is active (DP-224).
            const active = appointment.status === 'PENDING' || appointment.status === 'CONFIRMED'
            return (
              <TableRow key={appointment.appointmentId}>
                <TableCell>
                  {formatSlotDate(appointment.start, clinicTimeZone)}
                  <br />
                  {formatSlotTime(appointment.start, clinicTimeZone)} – {formatSlotTime(appointment.end, clinicTimeZone)}
                </TableCell>
                <TableCell>
                  <Typography sx={{ fontWeight: 600 }}>{item.patientName ?? 'Sin perfil'}</Typography>
                  {item.patientEmail && (
                    <Typography variant="body2" color="text.secondary">
                      {item.patientEmail}
                    </Typography>
                  )}
                </TableCell>
                <TableCell>{unitNames[appointment.careUnitId] ?? 'Unidad desconocida'}</TableCell>
                <TableCell>{professionalNames[appointment.professionalId] ?? 'Profesional desconocido'}</TableCell>
                <TableCell>
                  <StatusBadge status={appointment.status} />
                </TableCell>
                <TableCell align="right">
                  {active && (
                    <Button
                      variant="outlined"
                      color="error"
                      size="small"
                      aria-label={`Cancelar cita de ${item.patientName ?? 'paciente sin perfil'}`}
                      onClick={() => onCancel(item)}
                      sx={{ minHeight: 44 }}
                    >
                      Cancelar
                    </Button>
                  )}
                </TableCell>
              </TableRow>
            )
          })}
        </TableBody>
      </Table>
    </TableContainer>
  )
}

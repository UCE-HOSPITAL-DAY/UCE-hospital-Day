import { Button, Paper, Table, TableBody, TableCell, TableContainer, TableHead, TableRow } from '@mui/material'
import type { AdminClosedDay } from '@uce/shared'

interface ClosedDaysTableProps {
  closedDays: AdminClosedDay[]
  /** Today in the hospital's time zone (yyyy-MM-dd): only later days can be removed. */
  today: string
  removingId?: string
  onRemove: (closedDay: AdminClosedDay) => void
}

/** A closed day, for example "viernes, 1 de enero de 2027"; the date is already local, so it stays in UTC. */
function formatClosedDay(date: string): string {
  return new Intl.DateTimeFormat('es-EC', {
    timeZone: 'UTC',
    weekday: 'long',
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  }).format(new Date(`${date}T00:00:00Z`))
}

export default function ClosedDaysTable({ closedDays, today, removingId, onRemove }: ClosedDaysTableProps) {
  return (
    // On small screens the table scrolls inside its box instead of widening the page.
    <TableContainer component={Paper} variant="outlined" sx={{ overflowX: 'auto' }}>
      <Table aria-label="Días cerrados" sx={{ minWidth: 480 }}>
        <TableHead>
          <TableRow>
            <TableCell>Fecha</TableCell>
            <TableCell>Descripción</TableCell>
            <TableCell align="right">Acciones</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {closedDays.map((closedDay) => (
            <TableRow key={closedDay.id}>
              <TableCell>{formatClosedDay(closedDay.date)}</TableCell>
              <TableCell>{closedDay.description || '—'}</TableCell>
              <TableCell align="right">
                {/* A day that has started or passed stays as a record. */}
                {closedDay.date > today && (
                  <Button
                    variant="outlined"
                    color="error"
                    size="small"
                    aria-label={`Quitar ${formatClosedDay(closedDay.date)}`}
                    disabled={removingId !== undefined}
                    onClick={() => onRemove(closedDay)}
                    sx={{ minHeight: 44 }}
                  >
                    {removingId === closedDay.id ? 'Quitando…' : 'Quitar'}
                  </Button>
                )}
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </TableContainer>
  )
}

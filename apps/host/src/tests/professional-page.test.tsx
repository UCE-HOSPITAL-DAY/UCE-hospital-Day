import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError, NetworkError } from '@uce/shared'
import type { AppointmentSummary } from '@uce/shared'
import ProfessionalPage from '../pages/ProfessionalPage'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({
  getMyAgenda: vi.fn(),
  recordAttendance: vi.fn(),
}))

vi.mock('../api/client', () => ({ apiClient }))

function appointment(overrides: Partial<AppointmentSummary>): AppointmentSummary {
  return {
    appointmentId: 'appt-1',
    professionalId: 'pro-1',
    careUnitId: 'unit-1',
    // Monday 1 March 2027, 09:00–09:15 in Guayaquil.
    start: '2027-03-01T14:00:00Z',
    end: '2027-03-01T14:15:00Z',
    status: 'CONFIRMED',
    billingMode: 'FREE_STUDENT',
    ...overrides,
  }
}

function renderPage() {
  render(
    <ThemeProvider theme={theme}>
      <ProfessionalPage />
    </ThemeProvider>,
  )
}

/** The number shown in one summary tile, found by its label. */
function tile(label: string) {
  const summary = screen.getByRole('region', { name: 'Resumen del día' })
  return within(summary).getByText(label).nextElementSibling?.textContent
}

/** The data rows of the agenda table, without the header row. */
async function agendaRows() {
  const table = await screen.findByRole('table', { name: 'Citas del día' })
  return within(table).getAllByRole('row').slice(1)
}

beforeEach(() => {
  // 22:45 on Monday 1 March 2027 in Guayaquil, already Tuesday in UTC.
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2027-03-02T03:45:00Z'))
  apiClient.getMyAgenda.mockReset()
  apiClient.recordAttendance.mockReset()
})
afterEach(() => {
  cleanup()
  vi.useRealTimers()
})

describe('professional page', () => {
  it('loads the agenda of today in Guayaquil and shows each appointment with its actions', async () => {
    apiClient.getMyAgenda.mockResolvedValue([
      appointment({ appointmentId: 'a' }),
      appointment({
        appointmentId: 'b',
        start: '2027-03-01T15:00:00Z',
        end: '2027-03-01T15:15:00Z',
        status: 'CANCELLED',
      }),
    ])
    renderPage()

    expect(screen.getByRole('heading', { name: 'Agenda diaria' })).toBeTruthy()
    expect(screen.getByRole('heading', { name: 'Lunes, 1 de marzo' })).toBeTruthy()
    expect(screen.getByRole('status').textContent).toContain('Cargando la agenda')
    const [first, second] = await agendaRows()
    expect(first.textContent).toContain('09:00 – 09:15')
    expect(within(first).getByText('Confirmada')).toBeTruthy()
    expect(within(first).getByRole('button', { name: 'Asistió' })).toBeTruthy()
    expect(within(first).getByRole('button', { name: 'No asistió' })).toBeTruthy()
    expect(second.textContent).toContain('10:00 – 10:15')
    expect(within(second).getByText('Cancelada')).toBeTruthy()
    expect(within(second).queryByRole('button')).toBeNull()
    expect(within(second).getByText('Sin acciones')).toBeTruthy()
    expect([tile('Citas'), tile('Atendidas'), tile('Pendientes'), tile('No asistió')]).toEqual(['2', '0', '1', '0'])
    expect(apiClient.getMyAgenda).toHaveBeenCalledWith('2027-03-01')
    expect(screen.getByText(/solo puede consultar y actualizar las citas que tiene asignadas/)).toBeTruthy()
  })

  it('tells the professional when the day has no appointments', async () => {
    apiClient.getMyAgenda.mockResolvedValue([])
    renderPage()

    expect(await screen.findByText('No tienes citas asignadas para este día.')).toBeTruthy()
    expect(screen.queryByRole('table')).toBeNull()
    expect([tile('Citas'), tile('Atendidas'), tile('Pendientes'), tile('No asistió')]).toEqual(['0', '0', '0', '0'])
  })

  it('explains a failed load and tries again on request', async () => {
    apiClient.getMyAgenda.mockRejectedValueOnce(new NetworkError()).mockResolvedValueOnce([appointment({})])
    renderPage()

    expect(await screen.findByText('No se pudo conectar con el backend.')).toBeTruthy()
    fireEvent.click(screen.getByRole('button', { name: 'Reintentar' }))

    expect(await agendaRows()).toHaveLength(1)
    expect(apiClient.getMyAgenda).toHaveBeenCalledTimes(2)
  })

  it('moves to the previous and next days and back to today', async () => {
    apiClient.getMyAgenda.mockResolvedValue([])
    renderPage()
    await screen.findByText('No tienes citas asignadas para este día.')
    const today = screen.getByRole('button', { name: 'Hoy' }) as HTMLButtonElement
    expect(today.disabled).toBe(true)

    fireEvent.click(screen.getByRole('button', { name: 'Día siguiente' }))
    expect(screen.getByRole('heading', { name: 'Martes, 2 de marzo' })).toBeTruthy()
    await waitFor(() => expect(apiClient.getMyAgenda).toHaveBeenLastCalledWith('2027-03-02'))
    expect(today.disabled).toBe(false)

    fireEvent.click(screen.getByRole('button', { name: 'Hoy' }))
    fireEvent.click(screen.getByRole('button', { name: 'Día anterior' }))
    expect(screen.getByRole('heading', { name: 'Domingo, 28 de febrero' })).toBeTruthy()
    await waitFor(() => expect(apiClient.getMyAgenda).toHaveBeenLastCalledWith('2027-02-28'))
  })

  it.each([
    { button: 'Asistió', confirm: 'Sí, asistió', outcome: 'ATTENDED', label: 'Atendida', tile: 'Atendidas' },
    { button: 'No asistió', confirm: 'Sí, no asistió', outcome: 'NO_SHOW', label: 'Ausente', tile: 'No asistió' },
  ] as const)('records $outcome after a confirmation and updates the row and the tiles', async (row) => {
    apiClient.getMyAgenda.mockResolvedValue([appointment({})])
    apiClient.recordAttendance.mockResolvedValue(appointment({ status: row.outcome }))
    renderPage()
    const [first] = await agendaRows()

    fireEvent.click(within(first).getByRole('button', { name: row.button }))
    const dialog = screen.getByRole('dialog')
    expect(dialog.textContent).toContain('09:00 – 09:15')
    expect(dialog.textContent).toContain('no se puede cambiar')
    fireEvent.click(within(dialog).getByRole('button', { name: row.confirm }))

    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    const [updated] = await agendaRows()
    expect(within(updated).getByText(row.label)).toBeTruthy()
    expect(within(updated).getByText('Sin acciones')).toBeTruthy()
    expect(tile('Pendientes')).toBe('0')
    expect(tile(row.tile)).toBe('1')
    expect(apiClient.recordAttendance).toHaveBeenCalledWith('appt-1', row.outcome)
    expect(apiClient.getMyAgenda).toHaveBeenCalledTimes(1)
  })

  it('keeps the dialog open with the reason when the server rejects the result', async () => {
    apiClient.getMyAgenda.mockResolvedValue([appointment({})])
    apiClient.recordAttendance.mockRejectedValue(
      new ApiRequestError(422, 'Rejected', { status: 422, code: 'ATTENDANCE_TOO_EARLY', message: 'Rejected' }),
    )
    renderPage()
    const [first] = await agendaRows()

    fireEvent.click(within(first).getByRole('button', { name: 'No asistió' }))
    fireEvent.click(screen.getByRole('button', { name: 'Sí, no asistió' }))

    const dialog = screen.getByRole('dialog')
    expect(await within(dialog).findByText(/se registra desde la hora de fin de la cita/)).toBeTruthy()
    fireEvent.click(within(dialog).getByRole('button', { name: 'Volver' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    const [unchanged] = await agendaRows()
    expect(within(unchanged).getByText('Confirmada')).toBeTruthy()
    expect(tile('Pendientes')).toBe('1')
  })
})

import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError } from '@uce/shared'
import type { ScheduleBlock } from '@uce/shared'
import AdminSchedulesPage from '../pages/AdminSchedulesPage'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({
  getProfessionalSchedules: vi.fn(),
  createSchedule: vi.fn(),
  updateSchedule: vi.fn(),
}))

vi.mock('../api/client', () => ({ apiClient }))

function blockOf(overrides: Partial<ScheduleBlock> = {}): ScheduleBlock {
  return {
    id: 'schedule-1',
    professionalId: 'professional-1',
    day: 'MONDAY',
    start: '08:00',
    end: '12:00',
    active: true,
    ...overrides,
  }
}

function renderPage() {
  render(
    <ThemeProvider theme={theme}>
      <MemoryRouter initialEntries={['/admin/professionals/professional-1/schedules']}>
        <Routes>
          <Route path="/admin/professionals/:professionalId/schedules" element={<AdminSchedulesPage />} />
          <Route path="/admin/professionals" element={<p>Lista de profesionales</p>} />
        </Routes>
      </MemoryRouter>
    </ThemeProvider>,
  )
}

beforeEach(() => {
  apiClient.getProfessionalSchedules.mockReset()
  apiClient.createSchedule.mockReset()
  apiClient.updateSchedule.mockReset()
})
afterEach(cleanup)

describe('schedule administration page', () => {
  it('shows each block of the professional with its day, hours and state', async () => {
    apiClient.getProfessionalSchedules.mockResolvedValue([
      blockOf(),
      blockOf({ id: 'schedule-2', day: 'FRIDAY', start: '14:00', end: '16:00', active: false }),
    ])
    renderPage()

    expect(screen.getByRole('status').textContent).toContain('Cargando horarios')
    const rows = within(await screen.findByRole('table', { name: 'Horarios' })).getAllByRole('row')
    const [, first, second] = rows
    expect(first.textContent).toContain('Lunes')
    expect(first.textContent).toContain('08:00')
    expect(first.textContent).toContain('12:00')
    expect(first.textContent).toContain('Activo')
    expect(within(first).getByRole('button', { name: 'Editar bloque del Lunes de 08:00 a 12:00' })).toBeTruthy()
    expect(second.textContent).toContain('Viernes')
    expect(second.textContent).toContain('Inactivo')
    expect(apiClient.getProfessionalSchedules).toHaveBeenCalledWith('professional-1')
  })

  it('explains that the professional has no blocks yet and still offers to add one', async () => {
    apiClient.getProfessionalSchedules.mockResolvedValue([])
    renderPage()

    expect(await screen.findByText('Este profesional todavía no tiene horarios.')).toBeTruthy()
    expect(screen.queryByRole('table')).toBeNull()
    expect(screen.getByRole('button', { name: 'Agregar bloque' })).toBeTruthy()
  })

  it('explains a failed list and loads it again on retry', async () => {
    apiClient.getProfessionalSchedules
      .mockRejectedValueOnce(new ApiRequestError(403, 'Forbidden', { status: 403, code: 'FORBIDDEN', message: 'Forbidden' }))
      .mockResolvedValueOnce([blockOf()])
    renderPage()

    expect(await screen.findByText('Necesitas el rol de administrador para ver los horarios.')).toBeTruthy()
    fireEvent.click(screen.getByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByRole('table', { name: 'Horarios' })).toBeTruthy()
    expect(apiClient.getProfessionalSchedules).toHaveBeenCalledTimes(2)
  })

  it('adds a block and loads the list again from the server', async () => {
    apiClient.getProfessionalSchedules
      .mockResolvedValueOnce([])
      .mockResolvedValueOnce([blockOf({ day: 'TUESDAY', start: '09:00', end: '11:00' })])
    apiClient.createSchedule.mockResolvedValue(blockOf())
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: 'Agregar bloque' }))
    fireEvent.change(screen.getByLabelText(/^Día/), { target: { value: 'TUESDAY' } })
    fireEvent.change(screen.getByLabelText(/^Inicio/), { target: { value: '09:00' } })
    fireEvent.change(screen.getByLabelText(/^Fin/), { target: { value: '11:00' } })
    fireEvent.click(screen.getByRole('button', { name: 'Agregar' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    expect(apiClient.createSchedule).toHaveBeenCalledWith('professional-1', { day: 'TUESDAY', start: '09:00', end: '11:00' })
    expect(await screen.findByText('Martes')).toBeTruthy()
    expect(apiClient.getProfessionalSchedules).toHaveBeenCalledTimes(2)
  })

  it('deactivates a block and loads the list again from the server', async () => {
    apiClient.getProfessionalSchedules
      .mockResolvedValueOnce([blockOf()])
      .mockResolvedValueOnce([blockOf({ active: false })])
    apiClient.updateSchedule.mockResolvedValue(blockOf({ active: false }))
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: 'Editar bloque del Lunes de 08:00 a 12:00' }))
    fireEvent.click(screen.getByLabelText('Bloque activo'))
    fireEvent.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    expect(apiClient.updateSchedule).toHaveBeenCalledWith('schedule-1', { active: false })
    expect(await screen.findByText('Inactivo')).toBeTruthy()
    expect(apiClient.getProfessionalSchedules).toHaveBeenCalledTimes(2)
  })

  it('goes back to the list of professionals', async () => {
    apiClient.getProfessionalSchedules.mockResolvedValue([blockOf()])
    renderPage()

    fireEvent.click(await screen.findByRole('link', { name: 'Volver a profesionales' }))

    expect(screen.getByText('Lista de profesionales')).toBeTruthy()
  })
})

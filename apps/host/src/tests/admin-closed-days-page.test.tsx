import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError } from '@uce/shared'
import type { AdminClosedDay } from '@uce/shared'
import AdminClosedDaysPage from '../pages/AdminClosedDaysPage'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({ getClosedDays: vi.fn(), createClosedDay: vi.fn(), removeClosedDay: vi.fn() }))

vi.mock('../api/client', () => ({ apiClient }))

const past: AdminClosedDay = { id: 'closed-past', date: '2020-01-01', description: 'Año Nuevo' }
const future: AdminClosedDay = { id: 'closed-future', date: '2099-01-02', description: '' }

function renderPage() {
  render(
    <ThemeProvider theme={theme}>
      <AdminClosedDaysPage />
    </ThemeProvider>,
  )
}

beforeEach(() => {
  apiClient.getClosedDays.mockReset()
  apiClient.createClosedDay.mockReset()
  apiClient.removeClosedDay.mockReset()
})
afterEach(cleanup)

describe('closed days page', () => {
  it('lists the closed days and offers to remove only the ones that have not started', async () => {
    apiClient.getClosedDays.mockResolvedValue([past, future])
    renderPage()

    expect(screen.getByRole('status').textContent).toContain('Cargando días cerrados')
    const [, first, second] = within(await screen.findByRole('table', { name: 'Días cerrados' })).getAllByRole('row')
    expect(first.textContent).toContain('1 de enero de 2020')
    expect(first.textContent).toContain('Año Nuevo')
    expect(within(first).queryByRole('button')).toBeNull()
    expect(second.textContent).toContain('2 de enero de 2099')
    expect(within(second).getByRole('button', { name: /Quitar/ })).toBeTruthy()
  })

  it('explains that there are no closed days yet', async () => {
    apiClient.getClosedDays.mockResolvedValue([])
    renderPage()

    expect(await screen.findByText('Todavía no hay días cerrados registrados.')).toBeTruthy()
  })

  it('registers a closed day and loads the list again', async () => {
    apiClient.getClosedDays.mockResolvedValueOnce([]).mockResolvedValueOnce([future])
    apiClient.createClosedDay.mockResolvedValue(future)
    renderPage()
    await screen.findByText('Todavía no hay días cerrados registrados.')

    fireEvent.change(screen.getByLabelText(/Fecha/), { target: { value: '2099-01-02' } })
    fireEvent.change(screen.getByLabelText(/Descripción/), { target: { value: '  Feriado  ' } })
    fireEvent.click(screen.getByRole('button', { name: 'Registrar' }))

    expect(await screen.findByRole('table', { name: 'Días cerrados' })).toBeTruthy()
    expect(apiClient.createClosedDay).toHaveBeenCalledWith({ date: '2099-01-02', description: 'Feriado' })
  })

  it('shows why the backend did not accept the closed day', async () => {
    apiClient.getClosedDays.mockResolvedValue([])
    apiClient.createClosedDay.mockRejectedValue(
      new ApiRequestError(422, 'too close', {
        status: 422,
        code: 'CLOSED_DAY_NOT_ALLOWED',
        message: 'too close',
        timestamp: '2026-12-30T12:00:00Z',
        path: '/api/v1/admin/closed-days',
      }),
    )
    renderPage()
    await screen.findByText('Todavía no hay días cerrados registrados.')

    fireEvent.change(screen.getByLabelText(/Fecha/), { target: { value: '2026-12-31' } })
    fireEvent.click(screen.getByRole('button', { name: 'Registrar' }))

    expect(await screen.findByText(/hasta 36 horas antes de las 07:30 del día, y solo se quita/)).toBeTruthy()
  })

  it('removes a future closed day and loads the list again', async () => {
    apiClient.getClosedDays.mockResolvedValueOnce([future]).mockResolvedValueOnce([])
    apiClient.removeClosedDay.mockResolvedValue(undefined)
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /Quitar/ }))

    await waitFor(() => expect(screen.getByText('Todavía no hay días cerrados registrados.')).toBeTruthy())
    expect(apiClient.removeClosedDay).toHaveBeenCalledWith('closed-future')
  })
})

import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError, NetworkError } from '@uce/shared'
import type { AdminProfessional, AdminProfessionalPage, CareUnit } from '@uce/shared'
import AdminProfessionalsPage from '../pages/AdminProfessionalsPage'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({
  getAdminProfessionals: vi.fn(),
  getCareUnits: vi.fn(),
  updateProfessional: vi.fn(),
}))

vi.mock('../api/client', () => ({ apiClient }))

const units: CareUnit[] = [
  { id: 'unit-1', name: 'Medicina General', description: 'Consulta de medicina general', type: 'MEDICAL' },
  { id: 'unit-2', name: 'Odontología', description: 'Consulta odontológica', type: 'DENTAL' },
]

function professionalOf(overrides: Partial<AdminProfessional> = {}): AdminProfessional {
  return {
    id: 'professional-1',
    userId: 'user-1',
    careUnitId: 'unit-1',
    displayName: 'Andrea Salazar',
    active: true,
    ...overrides,
  }
}

function pageOf(items: AdminProfessional[], page = 0, totalItems = items.length): AdminProfessionalPage {
  return { items, page, size: 10, totalItems }
}

function renderPage() {
  render(
    <ThemeProvider theme={theme}>
      <MemoryRouter>
        <AdminProfessionalsPage />
      </MemoryRouter>
    </ThemeProvider>,
  )
}

beforeEach(() => {
  apiClient.getAdminProfessionals.mockReset()
  apiClient.getCareUnits.mockReset()
  apiClient.updateProfessional.mockReset()
  apiClient.getCareUnits.mockResolvedValue(units)
})
afterEach(cleanup)

describe('professional administration page', () => {
  it('shows each professional with the name of the care unit and the state', async () => {
    apiClient.getAdminProfessionals.mockResolvedValue(
      pageOf([professionalOf(), professionalOf({ id: 'professional-2', displayName: 'Mateo Ruiz', careUnitId: 'unit-9', active: false })]),
    )
    renderPage()

    expect(screen.getByRole('status').textContent).toContain('Cargando profesionales')
    const rows = within(await screen.findByRole('table', { name: 'Profesionales' })).getAllByRole('row')
    const [, first, second] = rows
    expect(first.textContent).toContain('Andrea Salazar')
    expect(first.textContent).toContain('Medicina General')
    expect(first.textContent).toContain('Activo')
    expect(within(first).getByRole('button', { name: 'Editar Andrea Salazar' })).toBeTruthy()
    expect(second.textContent).toContain('Mateo Ruiz')
    expect(second.textContent).toContain('Unidad inactiva')
    expect(second.textContent).toContain('Inactivo')
    expect(apiClient.getAdminProfessionals).toHaveBeenCalledWith(0, 10)
  })

  it('links each professional to the weekly schedule', async () => {
    apiClient.getAdminProfessionals.mockResolvedValue(pageOf([professionalOf()]))
    renderPage()

    const link = await screen.findByRole('link', { name: 'Horarios de Andrea Salazar' })

    expect(link.getAttribute('href')).toBe('/admin/professionals/professional-1/schedules')
  })

  it('explains that there are no professionals yet', async () => {
    apiClient.getAdminProfessionals.mockResolvedValue(pageOf([]))
    renderPage()

    expect(await screen.findByText('Todavía no hay profesionales.')).toBeTruthy()
    expect(screen.queryByRole('table')).toBeNull()
  })

  it('explains a failed list and loads it again on retry', async () => {
    apiClient.getAdminProfessionals
      .mockRejectedValueOnce(new ApiRequestError(403, 'Forbidden', { status: 403, code: 'FORBIDDEN', message: 'Forbidden' }))
      .mockResolvedValueOnce(pageOf([professionalOf()]))
    renderPage()

    expect(await screen.findByText('Necesitas el rol de administrador para ver los profesionales.')).toBeTruthy()
    fireEvent.click(screen.getByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByRole('table', { name: 'Profesionales' })).toBeTruthy()
    expect(apiClient.getAdminProfessionals).toHaveBeenCalledTimes(2)
  })

  it('explains failed care units, does not show the table without them and loads them again on retry', async () => {
    apiClient.getAdminProfessionals.mockResolvedValue(pageOf([professionalOf()]))
    apiClient.getCareUnits.mockRejectedValueOnce(new NetworkError()).mockResolvedValueOnce(units)
    renderPage()

    expect(await screen.findByText('Unidades: No se pudo conectar con el backend.')).toBeTruthy()
    expect(screen.queryByRole('table')).toBeNull()
    fireEvent.click(screen.getByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByRole('table', { name: 'Profesionales' })).toBeTruthy()
    expect(apiClient.getCareUnits).toHaveBeenCalledTimes(2)
  })

  it('asks the next page from the server when the administrator changes the page', async () => {
    apiClient.getAdminProfessionals
      .mockResolvedValueOnce(pageOf([professionalOf()], 0, 12))
      .mockResolvedValueOnce(pageOf([professionalOf({ id: 'professional-11', displayName: 'Lucía Mora' })], 1, 12))
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: 'Ir a la página 2' }))

    expect(await screen.findByText('Lucía Mora')).toBeTruthy()
    expect(apiClient.getAdminProfessionals).toHaveBeenLastCalledWith(1, 10)
  })

  it('edits a professional and loads the list again from the server', async () => {
    apiClient.getAdminProfessionals
      .mockResolvedValueOnce(pageOf([professionalOf()]))
      .mockResolvedValueOnce(pageOf([professionalOf({ displayName: 'Andrea Ruiz' })]))
    apiClient.updateProfessional.mockResolvedValue(professionalOf({ displayName: 'Andrea Ruiz' }))
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: 'Editar Andrea Salazar' }))
    fireEvent.change(screen.getByLabelText(/^Nombre/), { target: { value: 'Andrea Ruiz' } })
    fireEvent.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    expect(apiClient.updateProfessional).toHaveBeenCalledWith('professional-1', { displayName: 'Andrea Ruiz' })
    expect(await screen.findByText('Andrea Ruiz')).toBeTruthy()
    expect(apiClient.getAdminProfessionals).toHaveBeenCalledTimes(2)
    expect(apiClient.getCareUnits).toHaveBeenCalledTimes(1)
  })
})

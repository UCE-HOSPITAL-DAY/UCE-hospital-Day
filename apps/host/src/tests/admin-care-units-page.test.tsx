import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError } from '@uce/shared'
import type { AdminCareUnit, AdminCareUnitPage } from '@uce/shared'
import AdminCareUnitsPage from '../pages/AdminCareUnitsPage'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({ getAdminCareUnits: vi.fn(), updateCareUnit: vi.fn() }))

vi.mock('../api/client', () => ({ apiClient }))

function unitOf(overrides: Partial<AdminCareUnit> = {}): AdminCareUnit {
  return {
    id: 'unit-1',
    name: 'Medicina General',
    description: 'Consulta de medicina general',
    type: 'MEDICAL',
    active: true,
    tariff: { amountMinor: 1500, currency: 'USD' },
    ...overrides,
  }
}

function pageOf(items: AdminCareUnit[], page = 0, totalItems = items.length): AdminCareUnitPage {
  return { items, page, size: 10, totalItems }
}

function renderPage() {
  render(
    <MemoryRouter>
      <ThemeProvider theme={theme}>
        <AdminCareUnitsPage />
      </ThemeProvider>
    </MemoryRouter>,
  )
}

beforeEach(() => {
  apiClient.getAdminCareUnits.mockReset()
  apiClient.updateCareUnit.mockReset()
})
afterEach(cleanup)

describe('care unit administration page', () => {
  it('shows each unit with its type, synthetic tariff and state', async () => {
    apiClient.getAdminCareUnits.mockResolvedValue(
      pageOf([
        unitOf(),
        unitOf({
          id: 'unit-2',
          name: 'Nutrición',
          description: 'Consulta nutricional',
          type: 'NUTRITION',
          active: false,
          tariff: null,
        }),
      ]),
    )
    renderPage()

    expect(screen.getByRole('status').textContent).toContain('Cargando unidades')
    const rows = within(await screen.findByRole('table', { name: 'Unidades de atención' })).getAllByRole('row')
    const [, first, second] = rows
    expect(first.textContent).toContain('Medicina General')
    expect(first.textContent).toContain('MEDICAL')
    expect(first.textContent).toMatch(/15[.,]00/)
    expect(first.textContent).toContain('Activa')
    expect(within(first).getByRole('button', { name: 'Editar Medicina General' })).toBeTruthy()
    expect(second.textContent).toContain('Sin tarifa configurada')
    expect(second.textContent).toContain('Inactiva')
    expect(screen.getByText('Las tarifas son sintéticas, de prueba: no son precios oficiales.')).toBeTruthy()
    expect(apiClient.getAdminCareUnits).toHaveBeenCalledWith(0, 10)
  })

  it('explains that there are no care units yet', async () => {
    apiClient.getAdminCareUnits.mockResolvedValue(pageOf([]))
    renderPage()

    expect(await screen.findByText('Todavía no hay unidades de atención.')).toBeTruthy()
    expect(screen.queryByRole('table')).toBeNull()
  })

  it('explains a failed request and loads it again on retry', async () => {
    apiClient.getAdminCareUnits
      .mockRejectedValueOnce(new ApiRequestError(403, 'Forbidden', { status: 403, code: 'FORBIDDEN', message: 'Forbidden' }))
      .mockResolvedValueOnce(pageOf([unitOf()]))
    renderPage()

    expect(await screen.findByText('Necesitas el rol de administrador para ver las unidades.')).toBeTruthy()
    fireEvent.click(screen.getByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByRole('table', { name: 'Unidades de atención' })).toBeTruthy()
    expect(apiClient.getAdminCareUnits).toHaveBeenCalledTimes(2)
  })

  it('asks the next page from the server when the administrator changes the page', async () => {
    apiClient.getAdminCareUnits
      .mockResolvedValueOnce(pageOf([unitOf()], 0, 12))
      .mockResolvedValueOnce(pageOf([unitOf({ id: 'unit-11', name: 'Odontología' })], 1, 12))
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: 'Ir a la página 2' }))

    expect(await screen.findByText('Odontología')).toBeTruthy()
    expect(apiClient.getAdminCareUnits).toHaveBeenLastCalledWith(1, 10)
  })

  it('edits a unit and loads the list again from the server', async () => {
    apiClient.getAdminCareUnits
      .mockResolvedValueOnce(pageOf([unitOf()]))
      .mockResolvedValueOnce(pageOf([unitOf({ name: 'Medicina Familiar' })]))
    apiClient.updateCareUnit.mockResolvedValue(unitOf({ name: 'Medicina Familiar' }))
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: 'Editar Medicina General' }))
    fireEvent.change(screen.getByLabelText(/^Nombre/), { target: { value: 'Medicina Familiar' } })
    fireEvent.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    expect(apiClient.updateCareUnit).toHaveBeenCalledWith('unit-1', { name: 'Medicina Familiar' })
    expect(await screen.findByText('Medicina Familiar')).toBeTruthy()
    expect(apiClient.getAdminCareUnits).toHaveBeenCalledTimes(2)
  })

  it('links to the administration of the professionals', async () => {
    apiClient.getAdminCareUnits.mockResolvedValue(pageOf([unitOf()]))
    renderPage()

    expect(screen.getByRole('link', { name: 'Administrar profesionales' }).getAttribute('href')).toBe('/admin/professionals')
    await screen.findByRole('table', { name: 'Unidades de atención' })
  })
})

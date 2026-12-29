import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError } from '@uce/shared'
import type { AdminCareUnit } from '@uce/shared'
import CareUnitEditDialog from '../components/admin/CareUnitEditDialog'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({ updateCareUnit: vi.fn() }))

vi.mock('../api/client', () => ({ apiClient }))

const unit: AdminCareUnit = {
  id: 'unit-1',
  name: 'Medicina General',
  description: 'Consulta de medicina general',
  type: 'MEDICAL',
  active: true,
  tariff: { amountMinor: 1500, currency: 'USD' },
}

const onClose = vi.fn()
const onSaved = vi.fn()

function renderDialog() {
  render(
    <ThemeProvider theme={theme}>
      <CareUnitEditDialog unit={unit} onClose={onClose} onSaved={onSaved} />
    </ThemeProvider>,
  )
}

function write(label: RegExp, value: string) {
  fireEvent.change(screen.getByLabelText(label), { target: { value } })
}

function save() {
  fireEvent.click(screen.getByRole('button', { name: 'Guardar cambios' }))
}

function isDisabled(name: string) {
  return screen.getByRole('button', { name }).hasAttribute('disabled')
}

beforeEach(() => {
  apiClient.updateCareUnit.mockReset()
  apiClient.updateCareUnit.mockResolvedValue(unit)
  onClose.mockReset()
  onSaved.mockReset()
})
afterEach(cleanup)

describe('care unit edit dialog', () => {
  it('shows the stored values and keeps saving disabled until something changes', () => {
    renderDialog()

    expect((screen.getByLabelText(/^Nombre/) as HTMLInputElement).value).toBe('Medicina General')
    expect((screen.getByLabelText(/^Descripción/) as HTMLTextAreaElement).value).toBe('Consulta de medicina general')
    expect((screen.getByLabelText(/^Tipo/) as HTMLInputElement).value).toBe('MEDICAL')
    expect((screen.getByLabelText(/^Tarifa/) as HTMLInputElement).value).toBe('15.00')
    expect((screen.getByLabelText('Unidad activa') as HTMLInputElement).checked).toBe(true)
    expect(screen.getByText('Tarifa sintética de prueba: no es un precio oficial.')).toBeTruthy()
    expect(isDisabled('Guardar cambios')).toBe(true)
  })

  it('sends only the fields that changed, then closes and asks to reload', async () => {
    renderDialog()
    write(/^Nombre/, 'Medicina Familiar')

    save()

    await waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1))
    expect(apiClient.updateCareUnit).toHaveBeenCalledWith('unit-1', { name: 'Medicina Familiar' })
    expect(onClose).toHaveBeenCalledTimes(1)
  })

  it('sends the tariff in cents', async () => {
    renderDialog()
    write(/^Tarifa/, '20,50')

    save()

    await waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1))
    expect(apiClient.updateCareUnit).toHaveBeenCalledWith('unit-1', {
      tariff: { amountMinor: 2050, currency: 'USD' },
    })
  })

  it('warns that a unit without a tariff cannot be booked by paying patients and removes the tariff', async () => {
    renderDialog()
    write(/^Tarifa/, '')

    expect(screen.getByText(/Sin tarifa: los pacientes que deben pagar no podrán reservar esta unidad/)).toBeTruthy()
    save()

    await waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1))
    expect(apiClient.updateCareUnit).toHaveBeenCalledWith('unit-1', { tariff: null })
  })

  it('explains that deactivating keeps the history and sends the new state', async () => {
    renderDialog()
    expect(screen.getByText(/las citas y los pagos anteriores se conservan/)).toBeTruthy()
    fireEvent.click(screen.getByLabelText('Unidad activa'))

    save()

    await waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1))
    expect(apiClient.updateCareUnit).toHaveBeenCalledWith('unit-1', { active: false })
  })

  it.each(['abc', '0', '-5', '15.555'])('does not accept "%s" as a tariff', (text) => {
    renderDialog()

    write(/^Tarifa/, text)

    expect(screen.getByText('Escribe un monto en dólares mayor que 0, con hasta 2 decimales.')).toBeTruthy()
    expect(isDisabled('Guardar cambios')).toBe(true)
  })

  it('asks for the name and the type', () => {
    renderDialog()

    write(/^Nombre/, '  ')
    write(/^Tipo/, '')

    expect(screen.getByText('Escribe el nombre de la unidad.')).toBeTruthy()
    expect(screen.getByText('Escribe el tipo de la unidad.')).toBeTruthy()
    expect(isDisabled('Guardar cambios')).toBe(true)
  })

  it('explains a rejection inside the dialog and keeps it open', async () => {
    apiClient.updateCareUnit.mockRejectedValue(
      new ApiRequestError(409, 'Conflict', { status: 409, code: 'CARE_UNIT_NAME_TAKEN', message: 'Conflict' }),
    )
    renderDialog()
    write(/^Nombre/, 'Odontología')

    save()

    expect(await screen.findByText('Ya existe otra unidad con ese nombre.')).toBeTruthy()
    expect(onSaved).not.toHaveBeenCalled()
    expect(onClose).not.toHaveBeenCalled()
    expect(isDisabled('Guardar cambios')).toBe(false)
  })

  it('sends the change once and blocks a second click while saving', async () => {
    let finish: () => void = () => {}
    apiClient.updateCareUnit.mockReturnValue(
      new Promise<void>((resolve) => {
        finish = resolve
      }),
    )
    renderDialog()
    write(/^Nombre/, 'Medicina Familiar')

    save()
    const saving = screen.getByRole('button', { name: 'Guardando…' })
    expect(saving.hasAttribute('disabled')).toBe(true)
    expect(isDisabled('Cancelar')).toBe(true)
    fireEvent.click(saving)

    expect(apiClient.updateCareUnit).toHaveBeenCalledTimes(1)
    expect(onSaved).not.toHaveBeenCalled()

    finish()
    await waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1))
  })

  it('closes without sending anything when the administrator cancels', () => {
    renderDialog()
    write(/^Nombre/, 'Medicina Familiar')

    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }))

    expect(onClose).toHaveBeenCalledTimes(1)
    expect(apiClient.updateCareUnit).not.toHaveBeenCalled()
  })
})

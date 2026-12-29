import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError } from '@uce/shared'
import type { AdminProfessional, CareUnit } from '@uce/shared'
import ProfessionalEditDialog from '../components/admin/ProfessionalEditDialog'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({ updateProfessional: vi.fn() }))

vi.mock('../api/client', () => ({ apiClient }))

const professional: AdminProfessional = {
  id: 'professional-1',
  userId: 'user-1',
  careUnitId: 'unit-1',
  displayName: 'Andrea Salazar',
  active: true,
}

const units: CareUnit[] = [
  { id: 'unit-1', name: 'Medicina General', description: 'Consulta de medicina general', type: 'MEDICAL' },
  { id: 'unit-2', name: 'Odontología', description: 'Consulta odontológica', type: 'DENTAL' },
]

const onClose = vi.fn()
const onSaved = vi.fn()

function renderDialog(stored: AdminProfessional = professional) {
  render(
    <ThemeProvider theme={theme}>
      <ProfessionalEditDialog professional={stored} units={units} onClose={onClose} onSaved={onSaved} />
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
  apiClient.updateProfessional.mockReset()
  apiClient.updateProfessional.mockResolvedValue(professional)
  onClose.mockReset()
  onSaved.mockReset()
})
afterEach(cleanup)

describe('professional edit dialog', () => {
  it('shows the stored values and keeps saving disabled until something changes', () => {
    renderDialog()

    expect((screen.getByLabelText(/^Nombre/) as HTMLInputElement).value).toBe('Andrea Salazar')
    expect((screen.getByLabelText(/^Unidad de atención/) as HTMLSelectElement).value).toBe('unit-1')
    expect((screen.getByLabelText('Profesional activo') as HTMLInputElement).checked).toBe(true)
    expect(screen.getByText('Las citas anteriores conservan su unidad.')).toBeTruthy()
    expect(isDisabled('Guardar cambios')).toBe(true)
  })

  it('sends only the name that changed, without the extra spaces, then closes and asks to reload', async () => {
    renderDialog()
    write(/^Nombre/, '  Andrea Salazar Ruiz  ')

    save()

    await waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1))
    expect(apiClient.updateProfessional).toHaveBeenCalledWith('professional-1', { displayName: 'Andrea Salazar Ruiz' })
    expect(onClose).toHaveBeenCalledTimes(1)
  })

  it('moves the professional to another care unit', async () => {
    renderDialog()
    write(/^Unidad de atención/, 'unit-2')

    save()

    await waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1))
    expect(apiClient.updateProfessional).toHaveBeenCalledWith('professional-1', { careUnitId: 'unit-2' })
  })

  it('explains that deactivating keeps the history and sends the new state', async () => {
    renderDialog()
    expect(screen.getByText(/sus citas anteriores se conservan/)).toBeTruthy()
    fireEvent.click(screen.getByLabelText('Profesional activo'))

    save()

    await waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1))
    expect(apiClient.updateProfessional).toHaveBeenCalledWith('professional-1', { active: false })
  })

  it('asks for the name', () => {
    renderDialog()

    write(/^Nombre/, '  ')

    expect(screen.getByText('Escribe el nombre del profesional.')).toBeTruthy()
    expect(isDisabled('Guardar cambios')).toBe(true)
  })

  it('shows an inactive care unit as the current one and does not send it again', async () => {
    renderDialog({ ...professional, careUnitId: 'unit-9' })

    const select = screen.getByLabelText(/^Unidad de atención/) as HTMLSelectElement
    expect(select.value).toBe('unit-9')
    expect(screen.getByRole('option', { name: 'Unidad inactiva (actual)' })).toBeTruthy()
    write(/^Nombre/, 'Andrea Ruiz')
    save()

    await waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1))
    expect(apiClient.updateProfessional).toHaveBeenCalledWith('professional-1', { displayName: 'Andrea Ruiz' })
  })

  it('explains a care unit that cannot receive professionals inside the dialog and keeps it open', async () => {
    apiClient.updateProfessional.mockRejectedValue(
      new ApiRequestError(422, 'Unprocessable', { status: 422, code: 'CARE_UNIT_NOT_ASSIGNABLE', message: 'Unprocessable' }),
    )
    renderDialog()
    write(/^Unidad de atención/, 'unit-2')

    save()

    expect(await screen.findByText('La unidad elegida ya no está disponible. Elige otra.')).toBeTruthy()
    expect(onSaved).not.toHaveBeenCalled()
    expect(onClose).not.toHaveBeenCalled()
    expect(isDisabled('Guardar cambios')).toBe(false)
  })

  it('sends the change once and blocks a second click while saving', async () => {
    let finish: () => void = () => {}
    apiClient.updateProfessional.mockReturnValue(
      new Promise<void>((resolve) => {
        finish = resolve
      }),
    )
    renderDialog()
    write(/^Nombre/, 'Andrea Ruiz')

    save()
    const saving = screen.getByRole('button', { name: 'Guardando…' })
    expect(saving.hasAttribute('disabled')).toBe(true)
    expect(isDisabled('Cancelar')).toBe(true)
    fireEvent.click(saving)

    expect(apiClient.updateProfessional).toHaveBeenCalledTimes(1)
    expect(onSaved).not.toHaveBeenCalled()

    finish()
    await waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1))
  })

  it('closes without sending anything when the administrator cancels', () => {
    renderDialog()
    write(/^Nombre/, 'Andrea Ruiz')

    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }))

    expect(onClose).toHaveBeenCalledTimes(1)
    expect(apiClient.updateProfessional).not.toHaveBeenCalled()
  })
})

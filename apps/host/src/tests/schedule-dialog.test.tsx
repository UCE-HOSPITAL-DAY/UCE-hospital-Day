import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError } from '@uce/shared'
import type { ScheduleBlock } from '@uce/shared'
import ScheduleDialog from '../components/admin/ScheduleDialog'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({ createSchedule: vi.fn(), updateSchedule: vi.fn() }))

vi.mock('../api/client', () => ({ apiClient }))

const block: ScheduleBlock = {
  id: 'schedule-1',
  professionalId: 'professional-1',
  day: 'MONDAY',
  start: '08:00',
  end: '12:00',
  active: true,
}

const onClose = vi.fn()
const onSaved = vi.fn()

function renderDialog(stored: ScheduleBlock | null) {
  render(
    <ThemeProvider theme={theme}>
      <ScheduleDialog professionalId="professional-1" block={stored} onClose={onClose} onSaved={onSaved} />
    </ThemeProvider>,
  )
}

function write(label: RegExp, value: string) {
  fireEvent.change(screen.getByLabelText(label), { target: { value } })
}

function save(name: string) {
  fireEvent.click(screen.getByRole('button', { name }))
}

function isDisabled(name: string) {
  return screen.getByRole('button', { name }).hasAttribute('disabled')
}

beforeEach(() => {
  apiClient.createSchedule.mockReset()
  apiClient.createSchedule.mockResolvedValue(block)
  apiClient.updateSchedule.mockReset()
  apiClient.updateSchedule.mockResolvedValue(block)
  onClose.mockReset()
  onSaved.mockReset()
})
afterEach(cleanup)

describe('schedule dialog to add a block', () => {
  it('starts empty, without the active switch, and keeps saving disabled until both times are written', () => {
    renderDialog(null)

    expect(screen.getByRole('heading', { name: 'Agregar bloque' })).toBeTruthy()
    expect((screen.getByLabelText(/^Día/) as HTMLSelectElement).value).toBe('MONDAY')
    expect((screen.getByLabelText(/^Inicio/) as HTMLInputElement).value).toBe('')
    expect(screen.queryByLabelText('Bloque activo')).toBeNull()
    expect(isDisabled('Agregar')).toBe(true)
    write(/^Inicio/, '08:00')
    expect(isDisabled('Agregar')).toBe(true)
  })

  it('adds the block, closes and asks to reload', async () => {
    renderDialog(null)
    write(/^Día/, 'TUESDAY')
    write(/^Inicio/, '08:00')
    write(/^Fin/, '12:00')

    save('Agregar')

    await waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1))
    expect(apiClient.createSchedule).toHaveBeenCalledWith('professional-1', { day: 'TUESDAY', start: '08:00', end: '12:00' })
    expect(onClose).toHaveBeenCalledTimes(1)
  })

  it('asks for an end after the start before sending anything', () => {
    renderDialog(null)
    write(/^Inicio/, '10:00')
    write(/^Fin/, '10:00')

    expect(screen.getByText('La hora de fin debe ser posterior al inicio.')).toBeTruthy()
    expect(isDisabled('Agregar')).toBe(true)
    expect(apiClient.createSchedule).not.toHaveBeenCalled()
  })

  it('explains a block outside the institutional hours inside the dialog and keeps it open', async () => {
    apiClient.createSchedule.mockRejectedValue(
      new ApiRequestError(422, 'Unprocessable', {
        status: 422,
        code: 'SCHEDULE_OUTSIDE_INSTITUTIONAL_HOURS',
        message: 'Unprocessable',
      }),
    )
    renderDialog(null)
    write(/^Inicio/, '06:00')
    write(/^Fin/, '09:00')

    save('Agregar')

    expect(
      await screen.findByText('El horario debe ser de lunes a viernes, entre 07:30 y 16:00, en pasos de 15 minutos.'),
    ).toBeTruthy()
    expect(onSaved).not.toHaveBeenCalled()
    expect(onClose).not.toHaveBeenCalled()
    expect(isDisabled('Agregar')).toBe(false)
  })

  it('sends the block once and blocks a second click while saving', async () => {
    let finish: () => void = () => {}
    apiClient.createSchedule.mockReturnValue(
      new Promise<void>((resolve) => {
        finish = resolve
      }),
    )
    renderDialog(null)
    write(/^Inicio/, '08:00')
    write(/^Fin/, '12:00')

    save('Agregar')
    const saving = screen.getByRole('button', { name: 'Guardando…' })
    expect(saving.hasAttribute('disabled')).toBe(true)
    expect(isDisabled('Cancelar')).toBe(true)
    fireEvent.click(saving)

    expect(apiClient.createSchedule).toHaveBeenCalledTimes(1)
    expect(onSaved).not.toHaveBeenCalled()

    finish()
    await waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1))
  })

  it('closes without sending anything when the administrator cancels', () => {
    renderDialog(null)
    write(/^Inicio/, '08:00')

    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }))

    expect(onClose).toHaveBeenCalledTimes(1)
    expect(apiClient.createSchedule).not.toHaveBeenCalled()
  })
})

describe('schedule dialog to edit a block', () => {
  it('shows the stored values and keeps saving disabled until something changes', () => {
    renderDialog(block)

    expect(screen.getByRole('heading', { name: 'Editar bloque' })).toBeTruthy()
    expect((screen.getByLabelText(/^Día/) as HTMLSelectElement).value).toBe('MONDAY')
    expect((screen.getByLabelText(/^Inicio/) as HTMLInputElement).value).toBe('08:00')
    expect((screen.getByLabelText(/^Fin/) as HTMLInputElement).value).toBe('12:00')
    expect((screen.getByLabelText('Bloque activo') as HTMLInputElement).checked).toBe(true)
    expect(isDisabled('Guardar cambios')).toBe(true)
  })

  it('sends only the end that changed, then closes and asks to reload', async () => {
    renderDialog(block)
    write(/^Fin/, '13:00')

    save('Guardar cambios')

    await waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1))
    expect(apiClient.updateSchedule).toHaveBeenCalledWith('schedule-1', { end: '13:00' })
    expect(apiClient.createSchedule).not.toHaveBeenCalled()
    expect(onClose).toHaveBeenCalledTimes(1)
  })

  it('explains that deactivating keeps everything and sends the new state', async () => {
    renderDialog(block)
    expect(screen.getByText(/Desactivarlo no borra nada/)).toBeTruthy()
    fireEvent.click(screen.getByLabelText('Bloque activo'))

    save('Guardar cambios')

    await waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1))
    expect(apiClient.updateSchedule).toHaveBeenCalledWith('schedule-1', { active: false })
  })

  it('explains a block that no longer exists and keeps the dialog open', async () => {
    apiClient.updateSchedule.mockRejectedValue(
      new ApiRequestError(404, 'Not found', { status: 404, code: 'NOT_FOUND', message: 'Not found' }),
    )
    renderDialog(block)
    write(/^Día/, 'FRIDAY')

    save('Guardar cambios')

    expect(await screen.findByText('Este horario ya no existe. Actualiza la lista.')).toBeTruthy()
    expect(onSaved).not.toHaveBeenCalled()
    expect(onClose).not.toHaveBeenCalled()
  })
})

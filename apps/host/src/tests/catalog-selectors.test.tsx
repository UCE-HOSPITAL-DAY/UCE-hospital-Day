import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError, NetworkError, RequestTimeoutError } from '@uce/shared'
import type { CareUnit, Professional } from '@uce/shared'
import PatientPage from '../pages/PatientPage'

const apiClient = vi.hoisted(() => ({
  getCareUnits: vi.fn(),
  getProfessionals: vi.fn(),
  getProfessionalAvailability: vi.fn(),
  // The page also asks for closed days; a plain function keeps answering after vi.resetAllMocks().
  getClosedDayNotices: async () => [],
}))

vi.mock('../api/client', () => ({ apiClient }))

const cardiology: CareUnit = {
  id: 'unit-1',
  name: 'Cardiología',
  description: 'Consulta externa',
  type: 'OUTPATIENT',
}
const dermatology: CareUnit = {
  id: 'unit-2',
  name: 'Dermatología',
  description: '',
  type: 'OUTPATIENT',
}
const drPerez: Professional = { id: 'pro-1', careUnitId: 'unit-1', displayName: 'Dra. Ana Pérez' }
const drLopez: Professional = { id: 'pro-2', careUnitId: 'unit-1', displayName: 'Dr. Luis López' }
const drMora: Professional = { id: 'pro-3', careUnitId: 'unit-2', displayName: 'Dra. Eva Mora' }

afterEach(() => {
  cleanup()
  vi.resetAllMocks()
})

function deferred<T>() {
  let resolve!: (value: T) => void
  const promise = new Promise<T>((res) => {
    resolve = res
  })
  return { promise, resolve }
}

async function renderPage(units: CareUnit[] = [cardiology, dermatology]) {
  apiClient.getCareUnits.mockResolvedValue(units)
  apiClient.getProfessionalAvailability.mockResolvedValue({
    professionalId: 'pro-1',
    timeZone: 'America/Guayaquil',
    slots: [],
  })
  render(<PatientPage />)
  if (units.length > 0) await screen.findByLabelText('Unidad de atención')
}

function chooseUnit(id: string) {
  fireEvent.change(screen.getByLabelText('Unidad de atención'), { target: { value: id } })
}

function chooseProfessional(name: string) {
  fireEvent.click(screen.getByRole('option', { name }))
}

function selectedProfessionals() {
  return within(screen.getByLabelText('Profesional')).queryAllByRole('option', { selected: true })
}

describe('care unit and professional selectors', () => {
  it('loads the units and keeps the professional select disabled until a unit is chosen', async () => {
    await renderPage()

    expect(screen.getByRole('option', { name: 'Cardiología' })).toBeTruthy()
    expect(screen.getByRole('option', { name: 'Dermatología' })).toBeTruthy()
    expect((screen.getByLabelText('Profesional') as HTMLSelectElement).disabled).toBe(true)
    expect(screen.getByText('Aún no has elegido una unidad.')).toBeTruthy()
    expect(apiClient.getProfessionals).not.toHaveBeenCalled()
  })

  it('loads the professionals of the chosen unit', async () => {
    apiClient.getProfessionals.mockResolvedValue([drPerez, drLopez])
    await renderPage()

    chooseUnit('unit-1')

    expect(screen.getByText('Cargando profesionales…')).toBeTruthy()
    expect(await screen.findByRole('option', { name: 'Dra. Ana Pérez' })).toBeTruthy()
    expect(screen.getByRole('option', { name: 'Dr. Luis López' })).toBeTruthy()
    expect(apiClient.getProfessionals).toHaveBeenCalledWith('unit-1')

    chooseProfessional('Dr. Luis López')
    expect(screen.getByText('Unidad: Cardiología. Profesional: Dr. Luis López.')).toBeTruthy()
  })

  it('clears the chosen professional when the unit changes', async () => {
    apiClient.getProfessionals.mockImplementation(async (unitId: string) =>
      unitId === 'unit-1' ? [drPerez, drLopez] : [drMora],
    )
    await renderPage()
    chooseUnit('unit-1')
    await screen.findByRole('option', { name: 'Dra. Ana Pérez' })
    chooseProfessional('Dra. Ana Pérez')

    chooseUnit('unit-2')

    expect(await screen.findByRole('option', { name: 'Dra. Eva Mora' })).toBeTruthy()
    expect(screen.queryByRole('option', { name: 'Dra. Ana Pérez' })).toBeNull()
    expect(selectedProfessionals()).toHaveLength(0)
    expect(
      screen.getByText('Unidad: Dermatología. Aún no has elegido un profesional.'),
    ).toBeTruthy()
  })

  it('does not choose a professional automatically when the unit has only one', async () => {
    apiClient.getProfessionals.mockResolvedValue([drMora])
    await renderPage()

    chooseUnit('unit-2')

    expect(await screen.findByRole('option', { name: 'Dra. Eva Mora' })).toBeTruthy()
    expect(selectedProfessionals()).toHaveLength(0)
    expect(
      screen.getByText('Unidad: Dermatología. Aún no has elegido un profesional.'),
    ).toBeTruthy()
  })

  it('ignores the reply for a unit that is no longer chosen', async () => {
    const slow = deferred<Professional[]>()
    apiClient.getProfessionals.mockImplementation((unitId: string) =>
      unitId === 'unit-1' ? slow.promise : Promise.resolve([drMora]),
    )
    await renderPage()

    chooseUnit('unit-1')
    chooseUnit('unit-2')
    expect(await screen.findByRole('option', { name: 'Dra. Eva Mora' })).toBeTruthy()

    await act(async () => {
      slow.resolve([drPerez])
    })

    expect(screen.queryByRole('option', { name: 'Dra. Ana Pérez' })).toBeNull()
    expect(screen.getByRole('option', { name: 'Dra. Eva Mora' })).toBeTruthy()
  })

  it('explains when there are no units', async () => {
    await renderPage([])

    expect(await screen.findByText('No hay unidades disponibles.')).toBeTruthy()
    expect(screen.queryByText('Cargando unidades…')).toBeNull()
  })

  it('explains when the unit has no professionals', async () => {
    apiClient.getProfessionals.mockResolvedValue([])
    await renderPage()

    chooseUnit('unit-1')

    expect(
      await screen.findByText('Esta unidad no tiene profesionales disponibles.'),
    ).toBeTruthy()
    expect(screen.queryByText('Cargando profesionales…')).toBeNull()
  })

  it('stops loading and shows a readable error when the units cannot be loaded', async () => {
    apiClient.getCareUnits.mockRejectedValue(new NetworkError())
    render(<PatientPage />)

    expect(
      await screen.findByText('Unidades: No se pudo conectar con el backend.'),
    ).toBeTruthy()
    expect(screen.queryByText('Cargando unidades…')).toBeNull()
  })

  it('stops loading and shows a readable error when the professionals time out', async () => {
    apiClient.getProfessionals.mockRejectedValue(new RequestTimeoutError(10_000))
    await renderPage()

    chooseUnit('unit-1')

    expect(
      await screen.findByText('Profesionales: El backend no respondió a tiempo.'),
    ).toBeTruthy()
    expect(screen.queryByText('Cargando profesionales…')).toBeNull()
  })

  it('explains a missing patient role (403)', async () => {
    apiClient.getProfessionals.mockRejectedValue(new ApiRequestError(403, 'Forbidden'))
    await renderPage()

    chooseUnit('unit-1')

    expect(
      await screen.findByText('Profesionales: Necesitas el rol de paciente.'),
    ).toBeTruthy()
  })

  it('explains a unit that is no longer available (404)', async () => {
    apiClient.getProfessionals.mockRejectedValue(new ApiRequestError(404, 'Not found'))
    await renderPage()

    chooseUnit('unit-1')

    expect(
      await screen.findByText('Profesionales: La unidad ya no está disponible.'),
    ).toBeTruthy()
    expect(screen.queryByText('Cargando profesionales…')).toBeNull()
  })

  it('loads the units again when the patient retries after an error', async () => {
    apiClient.getCareUnits
      .mockRejectedValueOnce(new NetworkError())
      .mockResolvedValueOnce([cardiology])
    render(<PatientPage />)

    fireEvent.click(await screen.findByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByLabelText('Unidad de atención')).toBeTruthy()
    expect(apiClient.getCareUnits).toHaveBeenCalledTimes(2)
  })
})

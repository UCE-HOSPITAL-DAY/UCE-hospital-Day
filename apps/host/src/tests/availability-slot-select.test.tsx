import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError } from '@uce/shared'
import type {
  AvailabilitySlot,
  CareUnit,
  Professional,
  ProfessionalAvailability,
} from '@uce/shared'
import AvailabilitySlotSelect from '../components/AvailabilitySlotSelect'
import PatientPage from '../pages/PatientPage'

const apiClient = vi.hoisted(() => ({
  getCareUnits: vi.fn(),
  getProfessionals: vi.fn(),
  getProfessionalAvailability: vi.fn(),
  // The page also asks for closed days; a plain function keeps answering after vi.resetAllMocks().
  getClosedDayNotices: async () => [],
}))

vi.mock('../api/client', () => ({ apiClient }))

const cardiology: CareUnit = { id: 'unit-1', name: 'Cardiología', description: '', type: 'OUTPATIENT' }
const drPerez: Professional = { id: 'pro-1', careUnitId: 'unit-1', displayName: 'Dra. Ana Pérez' }
const drLopez: Professional = { id: 'pro-2', careUnitId: 'unit-1', displayName: 'Dr. Luis López' }

// Guayaquil is UTC-5: 12:30Z is 07:30, 20:45Z is 15:45 and 13:00Z on the next day is 08:00.
const opening: AvailabilitySlot = { start: '2026-12-16T12:30:00Z', end: '2026-12-16T12:45:00Z' }
const lastOfDay: AvailabilitySlot = { start: '2026-12-16T20:45:00Z', end: '2026-12-16T21:00:00Z' }
const nextDay: AvailabilitySlot = { start: '2026-12-17T13:00:00Z', end: '2026-12-17T13:15:00Z' }

function availability(slots: AvailabilitySlot[]): ProfessionalAvailability {
  return { professionalId: 'pro-1', timeZone: 'America/Guayaquil', slots }
}

afterEach(() => {
  cleanup()
  vi.resetAllMocks()
})

describe('availability slot selector', () => {
  it('asks for a professional before showing slots', () => {
    render(
      <AvailabilitySlotSelect
        state={{ status: 'idle' }}
        value={null}
        onChange={vi.fn()}
        onRetry={vi.fn()}
      />,
    )

    expect(screen.getByText('Elige primero un profesional para ver sus horarios.')).toBeTruthy()
  })

  it('shows the loading state', () => {
    render(
      <AvailabilitySlotSelect
        state={{ status: 'loading' }}
        value={null}
        onChange={vi.fn()}
        onRetry={vi.fn()}
      />,
    )

    expect(screen.getByText('Cargando horarios…')).toBeTruthy()
  })

  it('shows a readable error', () => {
    render(
      <AvailabilitySlotSelect
        state={{ status: 'error', message: 'No se pudo conectar con el backend.' }}
        value={null}
        onChange={vi.fn()}
        onRetry={vi.fn()}
      />,
    )

    expect(screen.getByText('Horarios: No se pudo conectar con el backend.')).toBeTruthy()
  })

  it('explains when there are no eligible slots', () => {
    render(
      <AvailabilitySlotSelect
        state={{ status: 'success', availability: availability([]) }}
        value={null}
        onChange={vi.fn()}
        onRetry={vi.fn()}
      />,
    )

    expect(
      screen.getByText('Este profesional no tiene horarios disponibles en las próximas 24 horas.'),
    ).toBeTruthy()
  })

  it('shows the slots in Guayaquil time grouped by local date and reports the chosen one', () => {
    const onChange = vi.fn()
    render(
      <AvailabilitySlotSelect
        state={{ status: 'success', availability: availability([opening, lastOfDay, nextDay]) }}
        value={null}
        onChange={onChange}
        onRetry={vi.fn()}
      />,
    )

    expect(screen.getAllByRole('radiogroup')).toHaveLength(2)
    expect(screen.getByLabelText('07:30')).toBeTruthy()
    expect(screen.getByLabelText('15:45')).toBeTruthy()
    expect(screen.getByLabelText('08:00')).toBeTruthy()
    expect(
      screen.getByText(
        'Elegir un horario no lo reserva: la disponibilidad se confirma al agendar la cita.',
      ),
    ).toBeTruthy()

    fireEvent.click(screen.getByLabelText('15:45'))

    expect(onChange).toHaveBeenCalledWith(lastOfDay)
  })
})

describe('availability on the patient page', () => {
  async function chooseUnitAndProfessional(professionalName: string) {
    render(<PatientPage />)
    fireEvent.change(await screen.findByLabelText('Unidad de atención'), {
      target: { value: 'unit-1' },
    })
    fireEvent.click(await screen.findByRole('option', { name: professionalName }))
  }

  it('clears the chosen slot when another professional is chosen', async () => {
    apiClient.getCareUnits.mockResolvedValue([cardiology])
    apiClient.getProfessionals.mockResolvedValue([drPerez, drLopez])
    apiClient.getProfessionalAvailability.mockResolvedValue(availability([opening]))
    await chooseUnitAndProfessional('Dra. Ana Pérez')

    fireEvent.click(await screen.findByRole('button', { name: /Citas disponibles/ }))
    fireEvent.click(await screen.findByLabelText('07:30'))
    const summary = screen.getByRole('region', { name: 'Resumen de la cita' })
    expect(summary.textContent).toContain('de 07:30 a 07:45')
    expect(apiClient.getProfessionalAvailability).toHaveBeenCalledWith('pro-1')

    fireEvent.click(screen.getByRole('option', { name: 'Dr. Luis López' }))

    await waitFor(() => expect(apiClient.getProfessionalAvailability).toHaveBeenCalledWith('pro-2'))
    expect(screen.getByRole('region', { name: 'Resumen de la cita' }).textContent).not.toContain('07:30')
  })

  it('explains a professional that is no longer available (404)', async () => {
    apiClient.getCareUnits.mockResolvedValue([cardiology])
    apiClient.getProfessionals.mockResolvedValue([drPerez])
    apiClient.getProfessionalAvailability.mockRejectedValue(new ApiRequestError(404, 'Not found'))
    await chooseUnitAndProfessional('Dra. Ana Pérez')

    expect(
      await screen.findByText('Horarios: El profesional ya no está disponible.'),
    ).toBeTruthy()
  })

  it('loads the slots again when the patient retries after an error', async () => {
    apiClient.getCareUnits.mockResolvedValue([cardiology])
    apiClient.getProfessionals.mockResolvedValue([drPerez])
    apiClient.getProfessionalAvailability
      .mockRejectedValueOnce(new ApiRequestError(503, 'Unavailable'))
      .mockResolvedValueOnce(availability([opening]))
    await chooseUnitAndProfessional('Dra. Ana Pérez')

    fireEvent.click(await screen.findByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByRole('button', { name: /Citas disponibles 1/ })).toBeTruthy()
    expect(apiClient.getProfessionalAvailability).toHaveBeenCalledTimes(2)
  })
})
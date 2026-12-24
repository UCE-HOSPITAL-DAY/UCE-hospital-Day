import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { AvailabilitySlot, CareUnit, Professional } from '@uce/shared'
import BookingStepper from '../components/booking/BookingStepper'
import BookingSummary from '../components/booking/BookingSummary'
import ProfessionalCardList from '../components/catalog/ProfessionalCardList'
import PatientPage from '../pages/PatientPage'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({
  getCareUnits: vi.fn(),
  getProfessionals: vi.fn(),
  getProfessionalAvailability: vi.fn(),
}))

vi.mock('../api/client', () => ({ apiClient }))

const RULE = 'Reserva entre 24 horas y 1 hora antes del inicio'
const TIME_ZONE = 'America/Guayaquil'
const cardiology: CareUnit = { id: 'unit-1', name: 'Cardiología', description: '', type: 'OUTPATIENT' }
const drPerez: Professional = { id: 'pro-1', careUnitId: 'unit-1', displayName: 'Dra. Ana Pérez' }
const drLopez: Professional = { id: 'pro-2', careUnitId: 'unit-1', displayName: 'Dr. Luis López' }
// Guayaquil is UTC-5: 12:30Z is 07:30.
const slot: AvailabilitySlot = { start: '2026-12-16T12:30:00Z', end: '2026-12-16T12:45:00Z' }

afterEach(() => {
  cleanup()
  vi.resetAllMocks()
})

function currentStep() {
  const steps = within(screen.getByRole('list', { name: 'Pasos para agendar la cita' }))
  return steps.getAllByRole('listitem').find((step) => step.getAttribute('aria-current') === 'step')
}

describe('booking stepper', () => {
  it('lists the three steps in order and marks the current one', () => {
    render(<BookingStepper activeStep={1} />)

    const steps = screen.getAllByRole('listitem')
    expect(steps).toHaveLength(3)
    expect(within(steps[0]).getByText('Unidad y profesional')).toBeTruthy()
    expect(within(steps[1]).getByText('Día y hora')).toBeTruthy()
    expect(within(steps[2]).getByText('Resumen')).toBeTruthy()
    expect(currentStep()).toBe(steps[1])
  })
})

describe('booking summary', () => {
  it('shows what is still missing and the booking rule', () => {
    render(<BookingSummary careUnit={null} professional={null} slot={null} timeZone={null} />)

    expect(screen.getAllByText('Sin elegir')).toHaveLength(3)
    expect(screen.getByRole('heading', { name: RULE })).toBeTruthy()
  })

  it('shows the unit, the professional and the slot in the time zone of the backend', () => {
    render(
      <BookingSummary
        careUnit={cardiology}
        professional={drPerez}
        slot={slot}
        timeZone={TIME_ZONE}
      />,
    )

    const details = screen.getAllByRole('definition').map((detail) => detail.textContent)
    expect(details).toEqual([
      'Cardiología',
      'Dra. Ana Pérez',
      'miércoles, 16 de diciembre, de 07:30 a 07:45',
    ])
  })
})

describe('professional cards', () => {
  it('move the focus with the arrow keys and choose only with Enter or Space', () => {
    const onChange = vi.fn()
    render(<ProfessionalCardList professionals={[drPerez, drLopez]} value={null} onChange={onChange} />)
    const [first, second] = screen.getAllByRole('option')
    expect([first.tabIndex, second.tabIndex]).toEqual([0, -1])

    first.focus()
    fireEvent.keyDown(first, { key: 'ArrowDown' })
    expect(document.activeElement).toBe(second)
    expect([first.tabIndex, second.tabIndex]).toEqual([-1, 0])
    expect(onChange).not.toHaveBeenCalled()

    fireEvent.keyDown(second, { key: 'Enter' })
    expect(onChange).toHaveBeenLastCalledWith(drLopez)

    fireEvent.keyDown(second, { key: 'Home' })
    expect(document.activeElement).toBe(first)
    fireEvent.keyDown(first, { key: ' ' })
    expect(onChange).toHaveBeenLastCalledWith(drPerez)
  })
})

describe('book appointment page', () => {
  beforeEach(() => {
    apiClient.getCareUnits.mockResolvedValue([cardiology])
    apiClient.getProfessionals.mockResolvedValue([drPerez, drLopez])
    apiClient.getProfessionalAvailability.mockResolvedValue({
      professionalId: 'pro-1',
      timeZone: TIME_ZONE,
      slots: [slot],
    })
  })

  it('moves through the steps, fills the summary and does not offer to confirm yet', async () => {
    render(
      <ThemeProvider theme={theme}>
        <PatientPage />
      </ThemeProvider>,
    )
    expect(screen.getByRole('heading', { level: 1, name: 'Agendar cita' })).toBeTruthy()
    expect(screen.getByText(RULE)).toBeTruthy()
    expect(currentStep()?.textContent).toContain('Unidad y profesional')

    fireEvent.change(await screen.findByLabelText('Unidad de atención'), {
      target: { value: 'unit-1' },
    })
    fireEvent.click(await screen.findByRole('option', { name: 'Dra. Ana Pérez' }))
    expect(currentStep()?.textContent).toContain('Día y hora')

    fireEvent.click(await screen.findByLabelText('07:30'))
    expect(currentStep()?.textContent).toContain('Resumen')
    const summary = within(screen.getByRole('region', { name: 'Resumen de la cita' }))
    expect(summary.getByText('Cardiología')).toBeTruthy()
    expect(summary.getByText('Dra. Ana Pérez')).toBeTruthy()
    expect(summary.getByText('miércoles, 16 de diciembre, de 07:30 a 07:45')).toBeTruthy()
    expect(screen.queryByRole('button')).toBeNull()

    fireEvent.click(screen.getByRole('option', { name: 'Dr. Luis López' }))
    expect(currentStep()?.textContent).toContain('Día y hora')
    expect(summary.getByText('Sin elegir')).toBeTruthy()
  })
})

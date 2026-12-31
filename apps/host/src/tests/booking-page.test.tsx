import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError } from '@uce/shared'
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
  // The page also asks for closed days; a plain function keeps answering after vi.resetAllMocks().
  getClosedDayNotices: async () => [],
  bookAppointment: vi.fn(),
  getCurrentUser: vi.fn(),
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

    // The slots of a day open from the calendar (DP-357).
    fireEvent.click(await screen.findByRole('button', { name: /Citas disponibles/ }))
    fireEvent.click(await screen.findByLabelText('07:30'))
    expect(currentStep()?.textContent).toContain('Resumen')
    const summary = within(screen.getByRole('region', { name: 'Resumen de la cita' }))
    expect(summary.getByText('Cardiología')).toBeTruthy()
    expect(summary.getByText('Dra. Ana Pérez')).toBeTruthy()
    expect(summary.getByText('miércoles, 16 de diciembre, de 07:30 a 07:45')).toBeTruthy()
    const confirm = screen.getByRole('button', { name: 'Confirmar cita' }) as HTMLButtonElement
    expect(confirm.disabled).toBe(false)

    fireEvent.click(screen.getByRole('option', { name: 'Dr. Luis López' }))
    expect(currentStep()?.textContent).toContain('Día y hora')
    expect(summary.getByText('Sin elegir')).toBeTruthy()
  })
})

describe('book appointment submission', () => {
  const booked = {
    appointmentId: 'appointment-1',
    professionalId: 'pro-1',
    careUnitId: 'unit-1',
    start: slot.start,
    end: slot.end,
  }

  beforeEach(() => {
    apiClient.getCareUnits.mockResolvedValue([cardiology])
    apiClient.getProfessionals.mockResolvedValue([drPerez])
    apiClient.getProfessionalAvailability.mockResolvedValue({
      professionalId: 'pro-1',
      timeZone: TIME_ZONE,
      slots: [slot],
    })
  })

  async function chooseSlot() {
    render(
      <ThemeProvider theme={theme}>
        <PatientPage />
      </ThemeProvider>,
    )
    fireEvent.change(await screen.findByLabelText('Unidad de atención'), {
      target: { value: 'unit-1' },
    })
    fireEvent.click(await screen.findByRole('option', { name: 'Dra. Ana Pérez' }))
    // The slots of a day open from the calendar (DP-357).
    fireEvent.click(await screen.findByRole('button', { name: /Citas disponibles/ }))
    fireEvent.click(await screen.findByLabelText('07:30'))
  }

  function confirmButton() {
    return screen.getByRole('button', { name: /Confirmar cita|Confirmando/ }) as HTMLButtonElement
  }

  it('keeps the confirm button disabled until a slot is chosen', async () => {
    render(
      <ThemeProvider theme={theme}>
        <PatientPage />
      </ThemeProvider>,
    )
    expect(confirmButton().disabled).toBe(true)
  })

  it('sends only the ids and the slot start, and shows a free student booking as confirmed', async () => {
    apiClient.bookAppointment.mockResolvedValue({
      ...booked,
      status: 'CONFIRMED',
      billingMode: 'FREE_STUDENT',
    })
    await chooseSlot()

    fireEvent.click(confirmButton())

    expect(await screen.findByText('Cita confirmada')).toBeTruthy()
    expect(apiClient.bookAppointment).toHaveBeenCalledWith({
      professionalId: 'pro-1',
      careUnitId: 'unit-1',
      slotStart: slot.start,
    })
    expect(screen.getByText('Cardiología')).toBeTruthy()
    expect(screen.getByText('miércoles, 16 de diciembre, 07:30 a 07:45')).toBeTruthy()
    expect(screen.queryByRole('button', { name: 'Confirmar cita' })).toBeNull()
    expect(screen.queryByRole('button', { name: 'Pagar ahora' })).toBeNull()
  })

  it('shows the amount and the hold of a booking that must be paid', async () => {
    apiClient.bookAppointment.mockResolvedValue({
      ...booked,
      status: 'PENDING',
      billingMode: 'SANDBOX_PAYMENT_REQUIRED',
      amountMinor: 1500,
      currency: 'USD',
      holdExpiresAt: '2026-12-16T11:30:00Z',
    })
    await chooseSlot()

    fireEvent.click(confirmButton())

    expect(await screen.findByText('Reserva pendiente de pago')).toBeTruthy()
    expect(screen.getByText(/Total a pagar: .*15,00/)).toBeTruthy()
    expect(
      screen.getByText('Tu horario queda apartado hasta miércoles, 16 de diciembre, 06:30.'),
    ).toBeTruthy()
  })

  it('offers to pay a booking that is still on hold', async () => {
    apiClient.bookAppointment.mockResolvedValue({
      ...booked,
      status: 'PENDING',
      billingMode: 'SANDBOX_PAYMENT_REQUIRED',
      amountMinor: 1500,
      currency: 'USD',
      holdExpiresAt: new Date(Date.now() + 30 * 60_000).toISOString(),
    })
    await chooseSlot()

    fireEvent.click(confirmButton())

    expect(await screen.findByRole('button', { name: 'Pagar ahora' })).toBeTruthy()
  })
  it('starts again from "Agendar otra cita"', async () => {
    apiClient.bookAppointment.mockResolvedValue({
      ...booked,
      status: 'CONFIRMED',
      billingMode: 'FREE_STUDENT',
    })
    await chooseSlot()
    fireEvent.click(confirmButton())

    fireEvent.click(await screen.findByRole('button', { name: 'Agendar otra cita' }))

    expect(await screen.findByLabelText('Unidad de atención')).toBeTruthy()
    expect(confirmButton().disabled).toBe(true)
  })

  it('explains that the slot was taken, clears it and loads the free slots again', async () => {
    apiClient.bookAppointment.mockRejectedValue(
      new ApiRequestError(409, 'taken', {
        status: 409,
        code: 'SLOT_UNAVAILABLE',
        message: 'taken',
      }),
    )
    await chooseSlot()
    expect(apiClient.getProfessionalAvailability).toHaveBeenCalledTimes(1)

    fireEvent.click(confirmButton())

    expect(await screen.findByText(/ya fue tomado/)).toBeTruthy()
    await waitFor(() => expect(apiClient.getProfessionalAvailability).toHaveBeenCalledTimes(2))
    expect(confirmButton().disabled).toBe(true)
  })

  it('explains a broken booking rule without clearing the slot', async () => {
    apiClient.bookAppointment.mockRejectedValue(
      new ApiRequestError(422, 'quota', {
        status: 422,
        code: 'PATIENT_QUOTA_EXCEEDED',
        message: 'quota',
      }),
    )
    await chooseSlot()

    fireEvent.click(confirmButton())

    expect(await screen.findByText(/máximo 2 activas/)).toBeTruthy()
    expect(apiClient.getProfessionalAvailability).toHaveBeenCalledTimes(1)
    expect(confirmButton().disabled).toBe(false)
  })

  it('creates the profile with /auth/me and books again when the profile is missing', async () => {
    apiClient.bookAppointment
      .mockRejectedValueOnce(
        new ApiRequestError(422, 'profile', {
          status: 422,
          code: 'PATIENT_PROFILE_REQUIRED',
          message: 'profile',
        }),
      )
      .mockResolvedValueOnce({ ...booked, status: 'CONFIRMED', billingMode: 'FREE_STUDENT' })
    apiClient.getCurrentUser.mockResolvedValue({})
    await chooseSlot()

    fireEvent.click(confirmButton())

    expect(await screen.findByText('Cita confirmada')).toBeTruthy()
    expect(apiClient.getCurrentUser).toHaveBeenCalledTimes(1)
    expect(apiClient.bookAppointment).toHaveBeenCalledTimes(2)
  })
})

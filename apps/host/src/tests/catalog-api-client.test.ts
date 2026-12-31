import axios from 'axios'
import type { AxiosAdapter } from 'axios'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createApiClient } from '@uce/shared'

const originalAdapter = axios.defaults.adapter

/** Answers every request with the given body and records the request. */
function respondWith(data: unknown) {
  const adapter = vi.fn<AxiosAdapter>(async (config) => ({
    data,
    status: 200,
    statusText: 'OK',
    headers: {},
    config,
  }))
  axios.defaults.adapter = adapter
  return adapter
}

function createClient() {
  return createApiClient({
    baseUrl: 'http://localhost:8080',
    getAccessToken: async () => 'token',
  })
}

afterEach(() => {
  axios.defaults.adapter = originalAdapter
})

describe('catalog API client', () => {
  it('reads the active units from GET /api/v1/units', async () => {
    const units = [{ id: 'unit-1', name: 'Cardiología', description: '', type: 'OUTPATIENT' }]
    const adapter = respondWith(units)

    await expect(createClient().getCareUnits()).resolves.toEqual(units)

    const request = adapter.mock.calls[0][0]
    expect(request.method).toBe('get')
    expect(request.baseURL).toBe('http://localhost:8080')
    expect(request.url).toBe('/api/v1/units')
  })

  it('reads the professionals of a unit from GET /api/v1/units/{careUnitId}/professionals', async () => {
    const professionals = [{ id: 'pro-1', careUnitId: 'unit-1', displayName: 'Dra. Ana Pérez' }]
    const adapter = respondWith(professionals)

    await expect(createClient().getProfessionals('unit-1')).resolves.toEqual(professionals)

    const request = adapter.mock.calls[0][0]
    expect(request.method).toBe('get')
    expect(request.url).toBe('/api/v1/units/unit-1/professionals')
  })

  it('encodes the unit id in the path', async () => {
    const adapter = respondWith([])

    await createClient().getProfessionals('a/b?c')

    expect(adapter.mock.calls[0][0].url).toBe('/api/v1/units/a%2Fb%3Fc/professionals')
  })
})

describe('booking API client', () => {
  it('books a slot with POST /api/v1/appointments and returns the booking', async () => {
    const booked = {
      appointmentId: 'appointment-1',
      status: 'CONFIRMED',
      billingMode: 'FREE_STUDENT',
    }
    const adapter = respondWith(booked)
    const request = {
      professionalId: 'pro-1',
      careUnitId: 'unit-1',
      slotStart: '2026-12-16T12:30:00Z',
    }

    await expect(createClient().bookAppointment(request)).resolves.toEqual(booked)

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('post')
    expect(sent.url).toBe('/api/v1/appointments')
    expect(JSON.parse(sent.data as string)).toEqual(request)
  })
})
describe('closed day notices API client', () => {
  it('reads the closed days of a range from GET /api/v1/closed-days', async () => {
    const notices = [{ date: '2027-01-01', description: 'Año Nuevo' }]
    const adapter = respondWith(notices)

    await expect(createClient().getClosedDayNotices('2026-12-31', '2027-01-01')).resolves.toEqual(notices)

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('get')
    expect(sent.url).toBe('/api/v1/closed-days')
    expect(sent.params).toEqual({ from: '2026-12-31', to: '2027-01-01' })
  })
})

describe('appointment cancellation API client', () => {
  it('cancels an appointment with PATCH /api/v1/appointments/{appointmentId}/cancel', async () => {
    const adapter = respondWith(undefined)

    await expect(createClient().cancelAppointment('appointment-1')).resolves.toBeUndefined()

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('patch')
    expect(sent.url).toBe('/api/v1/appointments/appointment-1/cancel')
  })

  it('encodes the appointment id in the path', async () => {
    const adapter = respondWith(undefined)

    await createClient().cancelAppointment('a/b?c')

    expect(adapter.mock.calls[0][0].url).toBe('/api/v1/appointments/a%2Fb%3Fc/cancel')
  })
})

describe('appointment rescheduling API client', () => {
  it('reschedules an appointment with PATCH /api/v1/appointments/{appointmentId}/reschedule', async () => {
    const adapter = respondWith(undefined)

    await expect(
      createClient().rescheduleAppointment('appointment-1', '2027-03-01T15:00:00Z'),
    ).resolves.toBeUndefined()

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('patch')
    expect(sent.url).toBe('/api/v1/appointments/appointment-1/reschedule')
    expect(JSON.parse(sent.data as string)).toEqual({ slotStart: '2027-03-01T15:00:00Z' })
  })

  it('encodes the appointment id in the path', async () => {
    const adapter = respondWith(undefined)

    await createClient().rescheduleAppointment('a/b?c', '2027-03-01T15:00:00Z')

    expect(adapter.mock.calls[0][0].url).toBe('/api/v1/appointments/a%2Fb%3Fc/reschedule')
  })
})

describe('care unit administration API client', () => {
  const unit = {
    id: 'unit-1',
    name: 'Medicina General',
    description: 'Consulta de medicina general',
    type: 'MEDICAL',
    active: true,
    tariff: { amountMinor: 1500, currency: 'USD' },
  }

  it('reads one page of care units from GET /api/v1/admin/units', async () => {
    const page = { items: [unit], page: 1, size: 10, totalItems: 11 }
    const adapter = respondWith(page)

    await expect(createClient().getAdminCareUnits(1, 10)).resolves.toEqual(page)

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('get')
    expect(sent.url).toBe('/api/v1/admin/units')
    expect(sent.params).toEqual({ page: 1, size: 10 })
  })

  it('changes only the sent fields with PATCH /api/v1/admin/units/{careUnitId}', async () => {
    const adapter = respondWith({ ...unit, active: false, tariff: null })
    const changes = { active: false, tariff: null }

    await expect(createClient().updateCareUnit('unit-1', changes)).resolves.toEqual({ ...unit, active: false, tariff: null })

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('patch')
    expect(sent.url).toBe('/api/v1/admin/units/unit-1')
    expect(JSON.parse(sent.data as string)).toEqual(changes)
  })

  it('encodes the care unit id in the path', async () => {
    const adapter = respondWith(unit)

    await createClient().updateCareUnit('a/b?c', { name: 'Odontología' })

    expect(adapter.mock.calls[0][0].url).toBe('/api/v1/admin/units/a%2Fb%3Fc')
  })
})

describe('professional administration API client', () => {
  const professional = {
    id: 'professional-1',
    userId: 'user-1',
    careUnitId: 'unit-1',
    displayName: 'Dra. Andrea Salazar',
    active: true,
  }

  it('reads one page of professionals from GET /api/v1/admin/professionals', async () => {
    const page = { items: [professional], page: 1, size: 10, totalItems: 11 }
    const adapter = respondWith(page)

    await expect(createClient().getAdminProfessionals(1, 10)).resolves.toEqual(page)

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('get')
    expect(sent.url).toBe('/api/v1/admin/professionals')
    expect(sent.params).toEqual({ page: 1, size: 10 })
  })

  it('changes only the sent fields with PATCH /api/v1/admin/professionals/{professionalId}', async () => {
    const adapter = respondWith({ ...professional, active: false })
    const changes = { active: false }

    await expect(createClient().updateProfessional('professional-1', changes)).resolves.toEqual({
      ...professional,
      active: false,
    })

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('patch')
    expect(sent.url).toBe('/api/v1/admin/professionals/professional-1')
    expect(JSON.parse(sent.data as string)).toEqual(changes)
  })

  it('encodes the professional id in the path', async () => {
    const adapter = respondWith(professional)

    await createClient().updateProfessional('a/b?c', { displayName: 'Dr. Mateo Ruiz' })

    expect(adapter.mock.calls[0][0].url).toBe('/api/v1/admin/professionals/a%2Fb%3Fc')
  })
})

describe('weekly schedule API client', () => {
  const block = {
    id: 'schedule-1',
    professionalId: 'professional-1',
    day: 'MONDAY',
    start: '08:00',
    end: '12:00',
    active: true,
  }

  it('reads the blocks of a professional from GET /api/v1/admin/professionals/{professionalId}/schedules', async () => {
    const adapter = respondWith([block])

    await expect(createClient().getProfessionalSchedules('professional-1')).resolves.toEqual([block])

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('get')
    expect(sent.url).toBe('/api/v1/admin/professionals/professional-1/schedules')
  })

  it('adds a block with POST /api/v1/admin/professionals/{professionalId}/schedules', async () => {
    const adapter = respondWith(block)
    const request = { day: 'MONDAY' as const, start: '08:00', end: '12:00' }

    await expect(createClient().createSchedule('professional-1', request)).resolves.toEqual(block)

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('post')
    expect(sent.url).toBe('/api/v1/admin/professionals/professional-1/schedules')
    expect(JSON.parse(sent.data as string)).toEqual(request)
  })

  it('changes only the sent fields with PATCH /api/v1/admin/schedules/{scheduleId}', async () => {
    const adapter = respondWith({ ...block, active: false })
    const changes = { active: false }

    await expect(createClient().updateSchedule('schedule-1', changes)).resolves.toEqual({
      ...block,
      active: false,
    })

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('patch')
    expect(sent.url).toBe('/api/v1/admin/schedules/schedule-1')
    expect(JSON.parse(sent.data as string)).toEqual(changes)
  })

  it('encodes the ids in the paths', async () => {
    const adapter = respondWith([])

    await createClient().getProfessionalSchedules('a/b?c')
    await createClient().updateSchedule('d/e?f', { active: true })

    expect(adapter.mock.calls[0][0].url).toBe('/api/v1/admin/professionals/a%2Fb%3Fc/schedules')
    expect(adapter.mock.calls[1][0].url).toBe('/api/v1/admin/schedules/d%2Fe%3Ff')
  })
})

describe('payment API client', () => {
  it('creates the checkout with POST /api/v1/payments/checkout and returns where to pay', async () => {
    const checkout = {
      paymentId: 'payment-1',
      checkoutUrl: 'https://checkout.stripe.com/c/pay/cs_test_example',
      holdExpiresAt: '2027-03-01T12:30:00Z',
    }
    const adapter = respondWith(checkout)

    await expect(createClient().createCheckout('appointment-1')).resolves.toEqual(checkout)

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('post')
    expect(sent.url).toBe('/api/v1/payments/checkout')
    expect(JSON.parse(sent.data as string)).toEqual({ appointmentId: 'appointment-1' })
  })
})

describe('administrator appointments API client', () => {
  it('reads one page of filtered appointments from GET /api/v1/admin/appointments', async () => {
    const page = { items: [], page: 0, size: 10, totalItems: 0 }
    const adapter = respondWith(page)

    await expect(
      createClient().getAdminAppointments({ careUnitId: 'unit-1', date: '2027-03-01', status: 'CONFIRMED' }, 0, 10),
    ).resolves.toEqual(page)

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('get')
    expect(sent.url).toBe('/api/v1/admin/appointments')
    expect(sent.params).toEqual({ careUnitId: 'unit-1', date: '2027-03-01', status: 'CONFIRMED', page: 0, size: 10 })
  })

  it('cancels an appointment for the hospital with the reason in the body', async () => {
    const adapter = respondWith(undefined)

    await expect(createClient().cancelAppointmentAsAdmin('a/b?c', 'El médico no llegó')).resolves.toBeUndefined()

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('patch')
    expect(sent.url).toBe('/api/v1/appointments/a%2Fb%3Fc/cancel')
    expect(JSON.parse(sent.data as string)).toEqual({ reason: 'El médico no llegó' })
  })
})

describe('closed days API client', () => {
  const closedDay = { id: 'closed-1', date: '2027-01-01', description: 'Año Nuevo' }

  it('reads the closed days from GET /api/v1/admin/closed-days', async () => {
    const adapter = respondWith([closedDay])

    await expect(createClient().getClosedDays()).resolves.toEqual([closedDay])

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('get')
    expect(sent.url).toBe('/api/v1/admin/closed-days')
  })

  it('registers a closed day with POST /api/v1/admin/closed-days', async () => {
    const adapter = respondWith(closedDay)
    const request = { date: '2027-01-01', description: 'Año Nuevo' }

    await expect(createClient().createClosedDay(request)).resolves.toEqual(closedDay)

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('post')
    expect(sent.url).toBe('/api/v1/admin/closed-days')
    expect(JSON.parse(sent.data as string)).toEqual(request)
  })

  it('removes a closed day with DELETE /api/v1/admin/closed-days/{closedDayId}', async () => {
    const adapter = respondWith(undefined)

    await expect(createClient().removeClosedDay('a/b?c')).resolves.toBeUndefined()

    const sent = adapter.mock.calls[0][0]
    expect(sent.method).toBe('delete')
    expect(sent.url).toBe('/api/v1/admin/closed-days/a%2Fb%3Fc')
  })
})

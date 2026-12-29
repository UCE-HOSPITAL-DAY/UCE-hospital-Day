import axios from 'axios'
import type { AxiosAdapter } from 'axios'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createApiClient, type AppointmentSummary } from '@uce/shared'

const originalAdapter = axios.defaults.adapter

const appointment: AppointmentSummary = {
  appointmentId: 'appointment-1',
  professionalId: 'pro-1',
  careUnitId: 'unit-1',
  start: '2027-03-01T13:00:00Z',
  end: '2027-03-01T13:15:00Z',
  status: 'CONFIRMED',
  billingMode: 'FREE_STUDENT',
}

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

describe('professional agenda API client', () => {
  it('reads one day from GET /api/v1/professionals/me/appointments', async () => {
    const adapter = respondWith([appointment])

    await expect(createClient().getMyAgenda('2027-03-01')).resolves.toEqual([appointment])

    const request = adapter.mock.calls[0][0]
    expect(request.method).toBe('get')
    expect(request.url).toBe('/api/v1/professionals/me/appointments')
    expect(request.params).toEqual({ date: '2027-03-01' })
  })

  it.each(['ATTENDED', 'NO_SHOW'] as const)(
    'records %s with PATCH /api/v1/appointments/{id}/status and returns the stored appointment',
    async (status) => {
      const stored = { ...appointment, status }
      const adapter = respondWith(stored)

      await expect(createClient().recordAttendance('appointment-1', status)).resolves.toEqual(stored)

      const request = adapter.mock.calls[0][0]
      expect(request.method).toBe('patch')
      expect(request.url).toBe('/api/v1/appointments/appointment-1/status')
      expect(JSON.parse(request.data as string)).toEqual({ status })
    },
  )

  it('encodes the appointment id in the path', async () => {
    const adapter = respondWith(appointment)

    await createClient().recordAttendance('a/b?c', 'ATTENDED')

    expect(adapter.mock.calls[0][0].url).toBe('/api/v1/appointments/a%2Fb%3Fc/status')
  })
})

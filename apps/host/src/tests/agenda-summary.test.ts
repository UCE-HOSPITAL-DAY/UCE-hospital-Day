import { describe, expect, it } from 'vitest'
import type { AppointmentStatus, AppointmentSummary } from '@uce/shared'
import { summarizeAgenda } from '../utils/agenda-summary'

function appointment(appointmentId: string, status: AppointmentStatus): AppointmentSummary {
  return {
    appointmentId,
    professionalId: 'pro-1',
    careUnitId: 'unit-1',
    start: '2027-03-01T14:00:00Z',
    end: '2027-03-01T14:15:00Z',
    status,
    billingMode: 'FREE_STUDENT',
  }
}

describe('summarizeAgenda', () => {
  it('counts every appointment of the day and each attendance situation', () => {
    const appointments = [
      appointment('a', 'CONFIRMED'),
      appointment('b', 'CONFIRMED'),
      appointment('c', 'ATTENDED'),
      appointment('d', 'NO_SHOW'),
      appointment('e', 'CANCELLED'),
      appointment('f', 'PENDING'),
    ]

    expect(summarizeAgenda(appointments)).toEqual({ total: 6, attended: 1, pending: 2, noShow: 1 })
  })

  it('gives zero in every tile for a day without appointments', () => {
    expect(summarizeAgenda([])).toEqual({ total: 0, attended: 0, pending: 0, noShow: 0 })
  })
})

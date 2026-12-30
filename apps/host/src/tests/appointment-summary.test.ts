import { describe, expect, it } from 'vitest'
import type { AppointmentStatus, AppointmentSummary } from '@uce/shared'
import {
  activeAppointments,
  canTryToCancel,
  canTryToReschedule,
  nextAppointment,
} from '../utils/appointment-summary'

function appointment(start: string, status: AppointmentStatus = 'CONFIRMED'): AppointmentSummary {
  return {
    appointmentId: `${start}-${status}`,
    professionalId: 'pro-1',
    careUnitId: 'unit-1',
    start,
    end: start,
    status,
    billingMode: 'FREE_STUDENT',
  }
}

const now = new Date('2027-03-01T12:00:00Z')

describe('appointment summary', () => {
  it('counts only pending and confirmed appointments as active', () => {
    const statuses = ['PENDING', 'CONFIRMED', 'ATTENDED', 'NO_SHOW', 'CANCELLED'] as const
    const appointments = statuses.map((status) => appointment('2027-03-02T14:00:00Z', status))

    expect(activeAppointments(appointments, now).map((item) => item.status)).toEqual(['PENDING', 'CONFIRMED'])
  })

  it.each([
    { name: 'one that ended before now', start: '2027-03-01T11:30:00Z', end: '2027-03-01T11:45:00Z', counts: false },
    { name: 'one that ends exactly now', start: '2027-03-01T11:45:00Z', end: '2027-03-01T12:00:00Z', counts: false },
    { name: 'one in progress', start: '2027-03-01T11:55:00Z', end: '2027-03-01T12:10:00Z', counts: true },
    { name: 'one in the future', start: '2027-03-01T13:00:00Z', end: '2027-03-01T13:15:00Z', counts: true },
  ])('uses the quota with $name: $counts', ({ start, end, counts }) => {
    const appointments = [{ ...appointment(start), end }, { ...appointment(start, 'PENDING'), end }]

    expect(activeAppointments(appointments, now)).toHaveLength(counts ? 2 : 0)
  })

  it('picks the earliest active appointment that has not started', () => {
    const later = appointment('2027-03-03T14:00:00Z')
    const sooner = appointment('2027-03-02T14:00:00Z', 'PENDING')
    const appointments = [
      later,
      sooner,
      appointment('2027-03-01T10:00:00Z'),
      appointment('2027-03-01T13:00:00Z', 'CANCELLED'),
    ]

    expect(nextAppointment(appointments, now)).toBe(sooner)
  })

  it('has no next appointment when none is upcoming', () => {
    const appointments = [appointment('2027-03-01T10:00:00Z'), appointment('2027-03-02T14:00:00Z', 'CANCELLED')]

    expect(nextAppointment(appointments, now)).toBeUndefined()
  })
})
describe('canTryToCancel', () => {
  it('offers cancelling only for an active appointment that has not started', () => {
    expect(canTryToCancel(appointment('2027-03-01T14:00:00Z'), now)).toBe(true)
    expect(canTryToCancel(appointment('2027-03-01T14:00:00Z', 'PENDING'), now)).toBe(true)
    expect(canTryToCancel(appointment('2027-03-01T14:00:00Z', 'CANCELLED'), now)).toBe(false)
    expect(canTryToCancel(appointment('2027-03-01T14:00:00Z', 'ATTENDED'), now)).toBe(false)
    expect(canTryToCancel(appointment('2027-03-01T11:00:00Z'), now)).toBe(false)
  })
})

describe('canTryToReschedule', () => {
  it('offers rescheduling only for a confirmed appointment that has not started', () => {
    expect(canTryToReschedule(appointment('2027-03-01T14:00:00Z'), now)).toBe(true)
    expect(canTryToReschedule(appointment('2027-03-01T14:00:00Z', 'PENDING'), now)).toBe(false)
    expect(canTryToReschedule(appointment('2027-03-01T14:00:00Z', 'CANCELLED'), now)).toBe(false)
    expect(canTryToReschedule(appointment('2027-03-01T14:00:00Z', 'ATTENDED'), now)).toBe(false)
    expect(canTryToReschedule(appointment('2027-03-01T11:00:00Z'), now)).toBe(false)
  })
})

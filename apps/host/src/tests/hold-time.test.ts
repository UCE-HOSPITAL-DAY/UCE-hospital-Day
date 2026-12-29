import { describe, expect, it } from 'vitest'
import { minutesLeft } from '../utils/hold-time'

const now = new Date('2027-03-01T12:00:00Z')

describe('minutesLeft', () => {
  it('counts the minutes until the hold ends', () => {
    expect(minutesLeft('2027-03-01T12:30:00Z', now)).toBe(30)
  })

  it('rounds a partial minute up, so the patient is not told 0 while time remains', () => {
    expect(minutesLeft('2027-03-01T12:00:01Z', now)).toBe(1)
  })

  it('is 0 once the hold ended', () => {
    expect(minutesLeft('2027-03-01T12:00:00Z', now)).toBe(0)
    expect(minutesLeft('2027-03-01T11:00:00Z', now)).toBe(0)
  })
})

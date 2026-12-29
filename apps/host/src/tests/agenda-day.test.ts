import { describe, expect, it } from 'vitest'
import { formatAgendaDay, shiftDay, todayIn } from '../utils/agenda-day'

describe('todayIn', () => {
  it('gives the clinic day, not the UTC day', () => {
    // 22:45 on Monday in Guayaquil is already Tuesday in UTC.
    expect(todayIn('America/Guayaquil', new Date('2027-03-02T03:45:00Z'))).toBe('2027-03-01')
  })

  it('gives the next clinic day right after midnight', () => {
    expect(todayIn('America/Guayaquil', new Date('2027-03-02T05:00:00Z'))).toBe('2027-03-02')
  })
})

describe('shiftDay', () => {
  it.each([
    ['2027-03-01', 1, '2027-03-02'],
    ['2027-03-01', -1, '2027-02-28'],
    ['2027-02-28', 1, '2027-03-01'],
    ['2028-02-28', 1, '2028-02-29'],
    ['2026-12-31', 1, '2027-01-01'],
    ['2027-01-01', -1, '2026-12-31'],
  ])('moves %s by %i days to %s', (day, days, expected) => {
    expect(shiftDay(day, days)).toBe(expected)
  })
})

describe('formatAgendaDay', () => {
  it('writes the weekday, the day and the month in Spanish', () => {
    expect(formatAgendaDay('2026-12-10')).toBe('Jueves, 10 de diciembre')
  })

  it('keeps the calendar date whatever the time zone of the device', () => {
    expect(formatAgendaDay('2027-03-01')).toBe('Lunes, 1 de marzo')
  })
})

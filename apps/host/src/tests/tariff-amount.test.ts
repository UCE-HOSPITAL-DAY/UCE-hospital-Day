import { describe, expect, it } from 'vitest'
import { minorToDollars, parseDollarsToMinor } from '../utils/tariff-amount'

describe('parseDollarsToMinor', () => {
  it.each([
    ['15', 1500],
    ['15.5', 1550],
    ['15.50', 1550],
    ['0.05', 5],
    ['19.99', 1999],
    ['1234.56', 123456],
    ['  12,30 ', 1230],
  ])('reads "%s" as %i cents', (text, amountMinor) => {
    expect(parseDollarsToMinor(text)).toBe(amountMinor)
  })

  it.each(['', '   ', '0', '0.00', '-5', '15.555', 'abc', '15 USD', '$15', '.5', '1e3', '99999999999999999999'])(
    'rejects "%s"',
    (text) => {
      expect(parseDollarsToMinor(text)).toBeNull()
    },
  )
})

describe('minorToDollars', () => {
  it.each([
    [1500, '15.00'],
    [1550, '15.50'],
    [5, '0.05'],
  ])('shows %i cents as %s', (amountMinor, dollars) => {
    expect(minorToDollars(amountMinor)).toBe(dollars)
  })

  it('gives back the same amount that was parsed', () => {
    expect(parseDollarsToMinor(minorToDollars(1999))).toBe(1999)
  })
})

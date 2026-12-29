const dollarsPattern = /^\d+(\.\d{1,2})?$/

/** Cents of an amount typed in dollars ("15" or "15,50"), or null when it is not a positive amount with at most two decimals. */
export function parseDollarsToMinor(text: string): number | null {
  const value = text.trim().replace(',', '.')
  if (!dollarsPattern.test(value)) return null
  const amountMinor = Math.round(Number(value) * 100)
  return Number.isSafeInteger(amountMinor) && amountMinor > 0 ? amountMinor : null
}

/** An amount in cents as dollars to edit: 1550 is "15.50". */
export function minorToDollars(amountMinor: number): string {
  return (amountMinor / 100).toFixed(2)
}

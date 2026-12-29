const millisecondsPerMinute = 60_000

/** Whole minutes left until the hold ends, rounded up; 0 once it ended. */
export function minutesLeft(holdExpiresAt: string, now: Date): number {
  const remaining = Date.parse(holdExpiresAt) - now.getTime()
  return Math.max(0, Math.ceil(remaining / millisecondsPerMinute))
}

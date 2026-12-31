/** What a patient sees of a closed day (DP-355): GET /api/v1/closed-days. */
export interface ClosedDayNotice {
  /** America/Guayaquil date, for example 2027-01-01. */
  date: string
  /** Empty when the administrator wrote none. */
  description: string
}

export interface ApiFieldError {
  field: string
  message: string
}

/** Structured error returned by the API (contract proposed in DP-288). */
export interface ApiError {
  status: number
  code: string
  message: string
  timestamp?: string
  path?: string
  details?: ApiFieldError[]
}
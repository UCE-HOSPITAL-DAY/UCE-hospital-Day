import type { ApiError } from '../models'

/** Any non-success HTTP response from the API. */
export class ApiRequestError extends Error {
  readonly status: number
  readonly body: ApiError | null

  constructor(status: number, message: string, body: ApiError | null = null) {
    super(message)
    this.name = 'ApiRequestError'
    this.status = status
    this.body = body
  }
}

/** 401: the access token is missing, expired or invalid. */
export class UnauthorizedError extends ApiRequestError {
  constructor(body: ApiError | null = null) {
    super(401, body?.message ?? 'Missing or invalid authentication', body)
    this.name = 'UnauthorizedError'
  }
}

/** No response: the server could not be reached (offline, DNS, CORS or connection refused). */
export class NetworkError extends ApiRequestError {
  constructor() {
    super(0, 'Could not reach the server')
    this.name = 'NetworkError'
  }
}

/** No response within the client timeout. */
export class RequestTimeoutError extends ApiRequestError {
  readonly timeoutMs: number

  constructor(timeoutMs: number) {
    super(0, `The server did not respond within ${timeoutMs / 1000} seconds`)
    this.name = 'RequestTimeoutError'
    this.timeoutMs = timeoutMs
  }
}

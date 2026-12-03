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
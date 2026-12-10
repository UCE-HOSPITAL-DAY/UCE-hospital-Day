import axios, { AxiosError } from 'axios'
import type { AxiosInstance } from 'axios'
import type { ApiError } from '../models'
import { ApiRequestError, NetworkError, RequestTimeoutError, UnauthorizedError } from './errors'

/** Default time to wait for a response before giving up. */
export const DEFAULT_REQUEST_TIMEOUT_MS = 10_000

export interface ApiClientOptions {
  /** Server origin without a path, for example http://localhost:8080 */
  baseUrl: string
  /** Returns the current access token, or null when nobody is signed in. */
  getAccessToken: () => Promise<string | null>
  /** Milliseconds to wait for a response. Defaults to DEFAULT_REQUEST_TIMEOUT_MS. */
  timeoutMs?: number
}

/** The error body shape is still a proposal (DP-288), so read it defensively. */
function toApiError(data: unknown): ApiError | null {
  if (typeof data !== 'object' || data === null) return null
  const candidate = data as Partial<ApiError>
  if (typeof candidate.code !== 'string' || typeof candidate.message !== 'string') {
    return null
  }
  return data as ApiError
}

export function createHttpClient({
  baseUrl,
  getAccessToken,
  timeoutMs = DEFAULT_REQUEST_TIMEOUT_MS,
}: ApiClientOptions): AxiosInstance {
  const http = axios.create({
    baseURL: baseUrl,
    headers: { Accept: 'application/json' },
    timeout: timeoutMs,
    // Report timeouts as ETIMEDOUT instead of the generic ECONNABORTED.
    transitional: { clarifyTimeoutError: true },
  })

  http.interceptors.request.use(async (config) => {
    const token = await getAccessToken()
    if (token) {
      config.headers.set('Authorization', `Bearer ${token}`)
    }
    return config
  })

  http.interceptors.response.use(undefined, (error: unknown) => {
    if (axios.isAxiosError(error) && error.response) {
      const { status, data } = error.response
      const body = toApiError(data)
      if (status === 401) {
        throw new UnauthorizedError(body)
      }
      throw new ApiRequestError(status, body?.message ?? error.message, body)
    }
    // No response at all. A cancelled request is left as it is.
    if (axios.isAxiosError(error) && error.code !== AxiosError.ERR_CANCELED) {
      if (error.code === AxiosError.ETIMEDOUT) throw new RequestTimeoutError(timeoutMs)
      throw new NetworkError()
    }
    throw error
  })

  return http
}
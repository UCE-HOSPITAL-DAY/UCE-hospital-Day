import axios from 'axios'
import type { AxiosInstance } from 'axios'
import type { ApiError } from '../models'
import { ApiRequestError, UnauthorizedError } from './errors'

export interface ApiClientOptions {
  /** Server origin without a path, for example http://localhost:8080 */
  baseUrl: string
  /** Returns the current access token, or null when nobody is signed in. */
  getAccessToken: () => Promise<string | null>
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

export function createHttpClient({ baseUrl, getAccessToken }: ApiClientOptions): AxiosInstance {
  const http = axios.create({
    baseURL: baseUrl,
    headers: { Accept: 'application/json' },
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
    throw error
  })

  return http
}
import type { UserProfile } from '../models'
import { createHttpClient } from './http-client'
import type { ApiClientOptions } from './http-client'

export interface HealthStatus {
  status: string
}

/** The two Sprint 2 endpoints shared by web, desktop and mobile. */
export function createApiClient(options: ApiClientOptions) {
  const http = createHttpClient(options)

  return {
    /** GET /health (public). */
    async getHealth(): Promise<HealthStatus> {
      const response = await http.get<HealthStatus>('/health')
      return response.data
    },
    /** GET /api/v1/auth/me (needs a valid access token). */
    async getCurrentUser(): Promise<UserProfile> {
      const response = await http.get<UserProfile>('/api/v1/auth/me')
      return response.data
    },
  }
}

export type ApiClient = ReturnType<typeof createApiClient>
import { createApiClient } from '@uce/shared'
import type { ApiClient } from '@uce/shared'
import { oidcSettings } from '../config/oidc'
import { platformAdapter } from '../config/platform'

const baseUrl = (import.meta.env.VITE_API_BASE_URL as string | undefined) || 'http://localhost:8080'

/** Key under which oidc-client-ts keeps the signed-in user in the platform's token storage. */
const userStorageKey = `oidc.user:${oidcSettings.authority}:${oidcSettings.client_id}`

async function getAccessToken(): Promise<string | null> {
  const stored = await platformAdapter.tokenStorage.get(userStorageKey)
  if (!stored) return null
  try {
    return (JSON.parse(stored) as { access_token?: string }).access_token ?? null
  } catch {
    return null
  }
}

export const apiClient: ApiClient = createApiClient({ baseUrl, getAccessToken })

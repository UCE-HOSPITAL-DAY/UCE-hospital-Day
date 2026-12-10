import { useEffect, useState } from 'react'
import { Alert, Stack, Typography } from '@mui/material'
import {
  ApiRequestError,
  NetworkError,
  RequestTimeoutError,
  UnauthorizedError,
} from '@uce/shared'
import { apiClient } from '../api/client'
import { useSession } from '../hooks/useSession'

type RequestState<T> =
  | { kind: 'loading' }
  | { kind: 'success'; data: T }
  | { kind: 'error'; message: string }

const loadHealth = () => apiClient.getHealth()
const loadCurrentUser = () => apiClient.getCurrentUser()

/** Readable message for each way a request can fail. */
function describeError(error: unknown): string {
  if (error instanceof UnauthorizedError) return 'Sesión no válida o expirada (401).'
  if (error instanceof RequestTimeoutError) return 'El backend no respondió a tiempo.'
  if (error instanceof NetworkError) return 'No se pudo conectar con el backend.'
  if (error instanceof ApiRequestError) return `El backend respondió con un error (${error.status}).`
  return 'Error inesperado al consultar el backend.'
}

function useRequest<T>(request: () => Promise<T>): RequestState<T> {
  const [state, setState] = useState<RequestState<T>>({ kind: 'loading' })

  useEffect(() => {
    let active = true
    request()
      .then((data) => {
        if (active) setState({ kind: 'success', data })
      })
      .catch((error: unknown) => {
        if (active) setState({ kind: 'error', message: describeError(error) })
      })
    return () => {
      active = false
    }
  }, [request])

  return state
}

function HealthLine() {
  const health = useRequest(loadHealth)
  if (health.kind === 'loading') return <Typography>Backend: comprobando…</Typography>
  if (health.kind === 'error') return <Alert severity="error">Backend: {health.message}</Alert>
  return <Alert severity="success">Backend: {health.data.status}</Alert>
}

function CurrentUserLine() {
  const user = useRequest(loadCurrentUser)
  if (user.kind === 'loading') return <Typography>Usuario: consultando…</Typography>
  if (user.kind === 'error') return <Alert severity="warning">Usuario: {user.message}</Alert>
  return (
    <Alert severity="info">
      Usuario: {user.data.fullName} ({user.data.roles.join(', ')})
    </Alert>
  )
}

/**
 * Shows what the shared API client returns for /health and, with a session, the user from
 * /api/v1/auth/me (the backend profile, not the token claims).
 */
export default function ApiStatus() {
  const { status } = useSession()
  return (
    <Stack spacing={1} sx={{ mt: 2 }}>
      <HealthLine />
      {status === 'authenticated' && <CurrentUserLine />}
    </Stack>
  )
}
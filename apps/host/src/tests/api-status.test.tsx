import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { NetworkError, RequestTimeoutError } from '@uce/shared'
import type { SessionStatus } from '../modules/identity'
import ApiStatus from '../components/ApiStatus'

const apiClient = vi.hoisted(() => ({
  getHealth: vi.fn(),
  getCurrentUser: vi.fn(),
}))
const session = vi.hoisted(() => ({ status: 'authenticated' as SessionStatus }))

vi.mock('../api/client', () => ({ apiClient }))
vi.mock('../hooks/useSession', () => ({ useSession: () => session }))

afterEach(() => {
  cleanup()
  vi.resetAllMocks()
  session.status = 'authenticated'
})

function renderStatus() {
  apiClient.getHealth.mockResolvedValue({ status: 'UP' })
  render(<ApiStatus />)
}

describe('ApiStatus', () => {
  it('shows the full name and roles returned by /auth/me', async () => {
    apiClient.getCurrentUser.mockResolvedValue({
      id: '1',
      email: 'doctor@example.com',
      fullName: 'Dra. Ana Pérez',
      roles: ['PROFESSIONAL', 'ADMIN'],
    })
    renderStatus()

    expect(await screen.findByText('Usuario: Dra. Ana Pérez (PROFESSIONAL, ADMIN)')).toBeTruthy()
    expect(await screen.findByText('Backend: UP')).toBeTruthy()
    expect(apiClient.getCurrentUser).toHaveBeenCalledTimes(1)
  })

  it('stops loading and shows a readable error when /auth/me cannot be reached', async () => {
    apiClient.getCurrentUser.mockRejectedValue(new NetworkError())
    renderStatus()

    expect(
      await screen.findByText('Usuario: No se pudo conectar con el backend.'),
    ).toBeTruthy()
    expect(screen.queryByText('Usuario: consultando…')).toBeNull()
  })

  it('stops loading and shows a readable error when /auth/me times out', async () => {
    apiClient.getCurrentUser.mockRejectedValue(new RequestTimeoutError(10_000))
    renderStatus()

    expect(await screen.findByText('Usuario: El backend no respondió a tiempo.')).toBeTruthy()
    expect(screen.queryByText('Usuario: consultando…')).toBeNull()
  })

  it('does not call /auth/me without a session', async () => {
    session.status = 'unauthenticated'
    renderStatus()

    expect(await screen.findByText('Backend: UP')).toBeTruthy()
    expect(apiClient.getCurrentUser).not.toHaveBeenCalled()
  })
})

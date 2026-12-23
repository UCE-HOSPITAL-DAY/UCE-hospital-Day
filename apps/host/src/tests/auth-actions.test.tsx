import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { UserRole } from '@uce/shared'
import AuthActions from '../components/AuthActions'

const session = vi.hoisted(() => ({ current: {} as Record<string, unknown> }))

vi.mock('../hooks/useSession', () => ({ useSession: () => session.current }))

function renderWith(roles: UserRole[]) {
  session.current = {
    status: 'authenticated',
    user: { id: '1', email: 'ana@ejemplo.test', fullName: 'Ana Pérez', roles },
    signIn: vi.fn(),
    signOut: vi.fn(),
  }
  render(<AuthActions />)
}

afterEach(cleanup)

describe('AuthActions', () => {
  it('shows the name and the role of the signed-in user', () => {
    renderWith(['PROFESSIONAL'])
    expect(screen.getByText('Ana Pérez')).toBeTruthy()
    expect(screen.getByText('Profesional')).toBeTruthy()
    expect(screen.getByRole('button', { name: 'Cerrar sesión' })).toBeTruthy()
  })

  it('lists every role of the user', () => {
    renderWith(['PATIENT', 'ADMIN'])
    expect(screen.getByText('Paciente, Administrador')).toBeTruthy()
  })

  it('shows only the name when the user has no known role', () => {
    renderWith([])
    expect(screen.getByText('Ana Pérez')).toBeTruthy()
    expect(screen.queryByText('Paciente')).toBeNull()
  })
})

import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import App from '../App'

vi.mock('../api/client', () => ({
  apiClient: {
    getHealth: () => new Promise(() => {}),
    getCurrentUser: () => new Promise(() => {}),
  },
}))

describe('host app smoke test', () => {
  it('renders the public landing page with its headline', () => {
    render(<App />)
    expect(
      screen.getByRole('heading', { level: 1, name: 'Tu cita médica, en menos de 2 minutos.' }),
    ).toBeTruthy()
  })
})
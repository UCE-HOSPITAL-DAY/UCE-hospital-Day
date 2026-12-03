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
  it('renders the first page with its title', () => {
    render(<App />)
    expect(
      screen.getAllByRole('heading', { name: 'Hospital del Día UCE' }).length,
    ).toBeGreaterThan(0)
  })
})
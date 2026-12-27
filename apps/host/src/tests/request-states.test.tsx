import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { EmptyState, ErrorState, LoadingState } from '../components/ui/RequestStates'

afterEach(() => {
  cleanup()
})

describe('shared request states', () => {
  it('announces the loading state to screen readers', () => {
    render(<LoadingState label="Cargando unidades…" />)

    expect(screen.getByRole('status').textContent).toContain('Cargando unidades…')
  })

  it('shows the empty message', () => {
    render(<EmptyState message="No hay unidades disponibles." />)

    expect(screen.getByText('No hay unidades disponibles.')).toBeTruthy()
  })

  it('shows the error and repeats the request on retry', () => {
    const onRetry = vi.fn()
    render(<ErrorState message="Unidades: No se pudo conectar con el backend." onRetry={onRetry} />)

    expect(screen.getByRole('alert').textContent).toContain(
      'Unidades: No se pudo conectar con el backend.',
    )
    fireEvent.click(screen.getByRole('button', { name: 'Reintentar' }))
    expect(onRetry).toHaveBeenCalledOnce()
  })
})
import { cleanup, render, screen } from '@testing-library/react'
import { Button, ThemeProvider } from '@mui/material'
import { afterEach, describe, expect, it } from 'vitest'
import { focusRing, theme } from '../styles/theme'

afterEach(cleanup)

function hexToRgb(hex: string): string {
  const [r, g, b] = [1, 3, 5].map((start) => parseInt(hex.slice(start, start + 2), 16))
  return `rgb(${r}, ${g}, ${b})`
}

describe('keyboard focus on buttons', () => {
  it('computes the inner ring on a MUI button that is focused with the keyboard', () => {
    render(
      <ThemeProvider theme={theme}>
        <Button className="Mui-focusVisible">Iniciar sesión</Button>
      </ThemeProvider>,
    )
    const button = screen.getByRole('button', { name: 'Iniciar sesión' })
    expect(window.getComputedStyle(button).boxShadow).toContain(hexToRgb(focusRing.inner))
  })
})

import { cleanup, render, screen } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, describe, expect, it } from 'vitest'
import PaymentReturnPage from '../pages/PaymentReturnPage'
import { theme } from '../styles/theme'

function renderPage(outcome: 'success' | 'cancel') {
  render(
    <ThemeProvider theme={theme}>
      <MemoryRouter>
        <PaymentReturnPage outcome={outcome} />
      </MemoryRouter>
    </ThemeProvider>,
  )
}

afterEach(cleanup)

describe('payment return page', () => {
  it('says the payment arrived without promising the appointment is confirmed yet', () => {
    renderPage('success')

    expect(screen.getByText('Recibimos tu pago')).toBeTruthy()
    expect(screen.getByText(/Estamos confirmando tu cita/)).toBeTruthy()
  })

  it('says that nothing was charged when the patient leaves the payment page', () => {
    renderPage('cancel')

    expect(screen.getByText('No completaste el pago')).toBeTruthy()
    expect(screen.getByText(/No se hizo ningún cobro/)).toBeTruthy()
  })

  it.each(['success', 'cancel'] as const)('links to the appointments and to a new booking (%s)', (outcome) => {
    renderPage(outcome)

    expect(screen.getByRole('link', { name: 'Ver mis citas' }).getAttribute('href')).toBe('/appointments')
    expect(screen.getByRole('link', { name: 'Agendar otra cita' }).getAttribute('href')).toBe('/patient')
  })
})

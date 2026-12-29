import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError } from '@uce/shared'
import PaymentAction from '../components/booking/PaymentAction'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({ createCheckout: vi.fn() }))
const redirectTo = vi.hoisted(() => vi.fn())

vi.mock('../api/client', () => ({ apiClient }))
vi.mock('../utils/redirect', () => ({ redirectTo }))

const checkout = {
  paymentId: 'payment-1',
  checkoutUrl: 'https://checkout.stripe.com/c/pay/cs_test_example',
  holdExpiresAt: '2099-01-01T00:00:00Z',
}
const inThirtyMinutes = () => new Date(Date.now() + 30 * 60_000).toISOString()
const aMinuteAgo = () => new Date(Date.now() - 60_000).toISOString()

function rejected(status: number, code: string) {
  return new ApiRequestError(status, 'Rejected', { status, code, message: 'Rejected' })
}

function renderAction(holdExpiresAt: string) {
  render(
    <ThemeProvider theme={theme}>
      <PaymentAction appointmentId="appointment-1" holdExpiresAt={holdExpiresAt} />
    </ThemeProvider>,
  )
}

beforeEach(() => {
  apiClient.createCheckout.mockReset()
  redirectTo.mockReset()
})
afterEach(() => {
  cleanup()
  vi.useRealTimers()
})

describe('payment action', () => {
  it('shows the minutes left and opens the Stripe page when the patient pays', async () => {
    apiClient.createCheckout.mockResolvedValue(checkout)
    renderAction(inThirtyMinutes())

    expect(screen.getByText('Te quedan 30 min para pagar.')).toBeTruthy()
    fireEvent.click(screen.getByRole('button', { name: 'Pagar ahora' }))

    const busy = await screen.findByRole('button', { name: 'Abriendo el pago…' })
    expect(busy.hasAttribute('disabled')).toBe(true)
    expect(apiClient.createCheckout).toHaveBeenCalledWith('appointment-1')
    await waitFor(() => expect(redirectTo).toHaveBeenCalledWith(checkout.checkoutUrl))
  })

  it('offers no payment once the hold has ended', () => {
    renderAction(aMinuteAgo())

    expect(screen.getByText(/El plazo para pagar venció/)).toBeTruthy()
    expect(screen.queryByRole('button', { name: 'Pagar ahora' })).toBeNull()
  })

  it('counts the minutes down and removes the button when the hold ends while the screen is open', () => {
    vi.useFakeTimers({ toFake: ['setInterval', 'clearInterval', 'Date'] })
    renderAction(inThirtyMinutes())
    expect(screen.getByText('Te quedan 30 min para pagar.')).toBeTruthy()

    act(() => {
      vi.advanceTimersByTime(20 * 60_000)
    })
    expect(screen.getByText('Te quedan 10 min para pagar.')).toBeTruthy()
    expect(screen.getByRole('button', { name: 'Pagar ahora' })).toBeTruthy()

    act(() => {
      vi.advanceTimersByTime(10 * 60_000)
    })
    expect(screen.getByText(/El plazo para pagar venció/)).toBeTruthy()
    expect(screen.queryByRole('button', { name: 'Pagar ahora' })).toBeNull()
  })

  it('explains a failure and lets the patient try again', async () => {
    apiClient.createCheckout.mockRejectedValue(rejected(503, 'PAYMENT_GATEWAY_UNAVAILABLE'))
    renderAction(inThirtyMinutes())

    fireEvent.click(screen.getByRole('button', { name: 'Pagar ahora' }))

    expect(await screen.findByText(/El pago en línea no está disponible/)).toBeTruthy()
    const retry = screen.getByRole('button', { name: 'Pagar ahora' })
    expect(retry.hasAttribute('disabled')).toBe(false)
  })

  it('removes the button when the server says the hold expired', async () => {
    apiClient.createCheckout.mockRejectedValue(rejected(422, 'PAYMENT_HOLD_EXPIRED'))
    renderAction(inThirtyMinutes())

    fireEvent.click(screen.getByRole('button', { name: 'Pagar ahora' }))

    expect(await screen.findByText(/El plazo para pagar venció/)).toBeTruthy()
    expect(screen.queryByRole('button', { name: 'Pagar ahora' })).toBeNull()
  })
})

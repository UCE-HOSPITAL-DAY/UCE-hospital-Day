import { act, renderHook } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiRequestError } from '@uce/shared'
import { usePayAppointment } from '../hooks/usePayAppointment'

const apiClient = vi.hoisted(() => ({ createCheckout: vi.fn() }))
const redirectTo = vi.hoisted(() => vi.fn())

vi.mock('../api/client', () => ({ apiClient }))
vi.mock('../utils/redirect', () => ({ redirectTo }))

const checkout = {
  paymentId: 'payment-1',
  checkoutUrl: 'https://checkout.stripe.com/c/pay/cs_test_example',
  holdExpiresAt: '2027-03-01T12:30:00Z',
}

function rejected(status: number, code: string) {
  return new ApiRequestError(status, 'Rejected', { status, code, message: 'Rejected' })
}

beforeEach(() => {
  apiClient.createCheckout.mockReset()
  redirectTo.mockReset()
})

describe('usePayAppointment', () => {
  it('opens the Stripe page and keeps the button busy while the window leaves', async () => {
    apiClient.createCheckout.mockResolvedValue(checkout)
    const { result } = renderHook(() => usePayAppointment())

    await act(() => result.current.pay('appointment-1'))

    expect(apiClient.createCheckout).toHaveBeenCalledWith('appointment-1')
    expect(redirectTo).toHaveBeenCalledWith(checkout.checkoutUrl)
    expect(result.current.state).toEqual({ status: 'redirecting' })
  })

  it('explains a gateway failure and stays on the page', async () => {
    apiClient.createCheckout.mockRejectedValue(rejected(502, 'PAYMENT_GATEWAY_ERROR'))
    const { result } = renderHook(() => usePayAppointment())

    await act(() => result.current.pay('appointment-1'))

    expect(redirectTo).not.toHaveBeenCalled()
    expect(result.current.state).toEqual({
      status: 'error',
      message: 'No pudimos abrir la pasarela de pago. Inténtalo de nuevo en unos minutos.',
      holdExpired: false,
    })
  })

  it('marks the error when the hold expired', async () => {
    apiClient.createCheckout.mockRejectedValue(rejected(422, 'PAYMENT_HOLD_EXPIRED'))
    const { result } = renderHook(() => usePayAppointment())

    await act(() => result.current.pay('appointment-1'))

    expect(result.current.state).toMatchObject({ status: 'error', holdExpired: true })
  })
})

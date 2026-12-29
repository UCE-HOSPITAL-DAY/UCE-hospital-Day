import { useState } from 'react'
import { apiClient } from '../api/client'
import {
  describeCheckoutError,
  isHoldExpiredError,
} from '../components/booking/payment-errors'
import { redirectTo } from '../utils/redirect'

export type PaymentState =
  | { status: 'idle' }
  | { status: 'redirecting' }
  | { status: 'error'; message: string; holdExpired: boolean }

export function usePayAppointment() {
  const [state, setState] = useState<PaymentState>({ status: 'idle' })

  async function pay(appointmentId: string): Promise<void> {
    setState({ status: 'redirecting' })
    try {
      const checkout = await apiClient.createCheckout(appointmentId)
      redirectTo(checkout.checkoutUrl)
    } catch (error: unknown) {
      setState({
        status: 'error',
        message: describeCheckoutError(error),
        holdExpired: isHoldExpiredError(error),
      })
    }
  }

  return { state, pay }
}

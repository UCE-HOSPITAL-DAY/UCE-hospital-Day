/** Answer of POST /api/v1/payments/checkout: where the patient pays and until when the slot is held. */
export interface CheckoutSession {
  paymentId: string
  checkoutUrl: string
  holdExpiresAt: string
}

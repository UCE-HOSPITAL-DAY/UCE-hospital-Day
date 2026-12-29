import { describe, expect, it } from 'vitest'
import { ApiRequestError, NetworkError } from '@uce/shared'
import { describeCheckoutError, isHoldExpiredError } from '../components/booking/payment-errors'

function rejected(status: number, code: string) {
  return new ApiRequestError(status, 'Rejected', { status, code, message: 'Rejected' })
}

describe('checkout errors', () => {
  it.each([
    {
      name: 'an appointment that cannot be paid',
      error: rejected(409, 'CHECKOUT_NOT_ALLOWED'),
      message: 'Esta cita ya no se puede pagar: puede estar confirmada, cancelada o ya pagada.',
    },
    {
      name: 'a hold that expired',
      error: rejected(422, 'PAYMENT_HOLD_EXPIRED'),
      message: 'El plazo para pagar venció y el horario se liberó. Reserva de nuevo.',
    },
    {
      name: 'a payment gateway that failed',
      error: rejected(502, 'PAYMENT_GATEWAY_ERROR'),
      message: 'No pudimos abrir la pasarela de pago. Inténtalo de nuevo en unos minutos.',
    },
    {
      name: 'a payment gateway that is not available',
      error: rejected(503, 'PAYMENT_GATEWAY_UNAVAILABLE'),
      message: 'El pago en línea no está disponible por ahora. Contacta al hospital.',
    },
    {
      name: 'an appointment that is not found',
      error: rejected(404, 'NOT_FOUND'),
      message: 'No encontramos esta cita. Actualiza tu lista de citas.',
    },
  ])('explains $name', ({ error, message }) => {
    expect(describeCheckoutError(error)).toBe(message)
  })

  it('falls back to the generic messages for other failures', () => {
    expect(describeCheckoutError(rejected(500, 'INTERNAL_ERROR'))).toBe(
      'El backend respondió con un error (500).',
    )
    expect(describeCheckoutError(new NetworkError())).toBe('No se pudo conectar con el backend.')
    expect(describeCheckoutError(new Error('boom'))).toBe(
      'Error inesperado al consultar el backend.',
    )
  })
})

describe('expired holds', () => {
  it('recognises only the expired hold error', () => {
    expect(isHoldExpiredError(rejected(422, 'PAYMENT_HOLD_EXPIRED'))).toBe(true)
    expect(isHoldExpiredError(rejected(409, 'CHECKOUT_NOT_ALLOWED'))).toBe(false)
    expect(isHoldExpiredError(new NetworkError())).toBe(false)
  })
})

import { ApiRequestError } from '@uce/shared'
import { describeCatalogError } from '../catalog/catalog-errors'
import { errorCodeOf } from './booking-errors'

const holdExpiredCode = 'PAYMENT_HOLD_EXPIRED'
export const holdExpiredMessage = 'El plazo para pagar venció y el horario se liberó. Reserva de nuevo.'

const messagesByCode: Record<string, string> = {
  CHECKOUT_NOT_ALLOWED:
    'Esta cita ya no se puede pagar: puede estar confirmada, cancelada o ya pagada.',
  [holdExpiredCode]: holdExpiredMessage,
  PAYMENT_GATEWAY_ERROR: 'No pudimos abrir la pasarela de pago. Inténtalo de nuevo en unos minutos.',
  PAYMENT_GATEWAY_UNAVAILABLE: 'El pago en línea no está disponible por ahora. Contacta al hospital.',
}

/** Readable message for each way opening the checkout can fail. */
export function describeCheckoutError(error: unknown): string {
  const code = errorCodeOf(error)
  if (code && messagesByCode[code]) return messagesByCode[code]
  if (error instanceof ApiRequestError && error.status === 404) {
    return 'No encontramos esta cita. Actualiza tu lista de citas.'
  }
  return describeCatalogError(error)
}

/** True when the hold of the slot ended before the patient paid. */
export function isHoldExpiredError(error: unknown): boolean {
  return errorCodeOf(error) === holdExpiredCode
}

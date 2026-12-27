import { ApiRequestError } from '@uce/shared'
import { describeCatalogError } from '../catalog/catalog-errors'

export const profileRequiredCode = 'PATIENT_PROFILE_REQUIRED'

const messagesByCode: Record<string, string> = {
  SLOT_UNAVAILABLE:
    'Ese horario ya fue tomado o ya tienes otra cita a esa hora. Elige otro horario.',
  PATIENT_QUOTA_EXCEEDED:
    'Alcanzaste el límite de citas: máximo 2 activas y 1 por unidad y día.',
  SLOT_OUTSIDE_BOOKING_WINDOW: 'Solo puedes reservar entre 24 horas y 1 hora antes del inicio.',
  [profileRequiredCode]:
    'No pudimos crear tu perfil: verifica tu correo e inténtalo de nuevo.',
  SERVICE_TARIFF_MISSING: 'Este servicio aún no tiene tarifa. Contacta al hospital.',
}

const staleSlotCodes = ['SLOT_UNAVAILABLE', 'SLOT_OUTSIDE_BOOKING_WINDOW']

export function errorCodeOf(error: unknown): string | null {
  return error instanceof ApiRequestError ? (error.body?.code ?? null) : null
}

export function describeBookingError(error: unknown): string {
  const code = errorCodeOf(error)
  return (code && messagesByCode[code]) || describeCatalogError(error)
}

export function isStaleSlotError(error: unknown): boolean {
  const code = errorCodeOf(error)
  return code !== null && staleSlotCodes.includes(code)
}

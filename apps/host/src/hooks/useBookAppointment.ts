import { useState } from 'react'
import type { BookAppointmentRequest, BookedAppointment } from '@uce/shared'
import { apiClient } from '../api/client'
import {
  describeBookingError,
  errorCodeOf,
  isStaleSlotError,
  profileRequiredCode,
} from '../components/booking/booking-errors'

export type BookingState =
  | { status: 'idle' }
  | { status: 'submitting' }
  | { status: 'error'; message: string; slotIsStale: boolean }
  | { status: 'booked'; appointment: BookedAppointment }

async function bookSyncingTheProfile(request: BookAppointmentRequest): Promise<BookedAppointment> {
  try {
    return await apiClient.bookAppointment(request)
  } catch (error: unknown) {
    if (errorCodeOf(error) !== profileRequiredCode) throw error
    await apiClient.getCurrentUser()
    return apiClient.bookAppointment(request)
  }
}

export function useBookAppointment() {
  const [state, setState] = useState<BookingState>({ status: 'idle' })

  async function book(request: BookAppointmentRequest): Promise<BookingState> {
    setState({ status: 'submitting' })
    let next: BookingState
    try {
      next = { status: 'booked', appointment: await bookSyncingTheProfile(request) }
    } catch (error: unknown) {
      next = {
        status: 'error',
        message: describeBookingError(error),
        slotIsStale: isStaleSlotError(error),
      }
    }
    setState(next)
    return next
  }

  function reset() {
    setState({ status: 'idle' })
  }

  return { state, book, reset }
}

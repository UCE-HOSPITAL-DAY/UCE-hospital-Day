/** A free 15-minute slot; start and end are ISO 8601 instants in UTC. */
export interface AvailabilitySlot {
  start: string
  end: string
}

/** Free slots of a professional returned by GET /api/v1/professionals/{id}/availability. */
export interface ProfessionalAvailability {
  professionalId: string
  timeZone: string
  slots: AvailabilitySlot[]
}
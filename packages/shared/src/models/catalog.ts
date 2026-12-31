/** Active healthcare unit returned by GET /api/v1/units (DP-104). */
export interface CareUnit {
  id: string
  name: string
  description: string
  type: string
}

/** Active professional returned by GET /api/v1/units/{careUnitId}/professionals (DP-104). */
export interface Professional {
  id: string
  careUnitId: string
  displayName: string
}

/** Tariff of a care unit, in minor units (cents): 1500 is 15.00 USD. */
export interface CareUnitTariff {
  amountMinor: number
  currency: string
}

/** Care unit as the administrator sees it, active or not, returned by /api/v1/admin/units (DP-165). */
export interface AdminCareUnit {
  id: string
  name: string
  description: string
  type: string
  active: boolean
  /** Absent or null when the unit has no tariff configured. */
  tariff?: CareUnitTariff | null
}

/** One page of the care units returned by GET /api/v1/admin/units (DP-165). */
export interface AdminCareUnitPage {
  items: AdminCareUnit[]
  /** Zero-based page number. */
  page: number
  size: number
  totalItems: number
}

/** Fields to change with PATCH /api/v1/admin/units/{id}: a missing field stays as it is and a null tariff removes it. */
export interface UpdateCareUnitRequest {
  name?: string
  description?: string
  type?: string
  active?: boolean
  tariff?: CareUnitTariff | null
}

/** Professional as the administrator sees it, active or not, returned by /api/v1/admin/professionals. */
export interface AdminProfessional {
  id: string
  userId: string
  careUnitId: string
  displayName: string
  active: boolean
}

/** One page of the professionals returned by GET /api/v1/admin/professionals. */
export interface AdminProfessionalPage {
  items: AdminProfessional[]
  /** Zero-based page number. */
  page: number
  size: number
  totalItems: number
}

/** Fields to change with PATCH /api/v1/admin/professionals/{id}: a missing field stays as it is. */
export interface UpdateProfessionalRequest {
  careUnitId?: string
  displayName?: string
  active?: boolean
}

/** Weekdays of the institutional hours, named as the API names them: Monday to Friday (BR-01). */
export type ScheduleDay = 'MONDAY' | 'TUESDAY' | 'WEDNESDAY' | 'THURSDAY' | 'FRIDAY'

/** Block of a professional's weekly schedule, active or not, in America/Guayaquil local time ("HH:mm"). */
export interface ScheduleBlock {
  id: string
  professionalId: string
  day: ScheduleDay
  start: string
  end: string
  active: boolean
}

/** Body of POST /api/v1/admin/professionals/{id}/schedules: the block starts active. */
export interface NewScheduleBlockRequest {
  day: ScheduleDay
  start: string
  end: string
}

/** Fields to change with PATCH /api/v1/admin/schedules/{id}: a missing field stays as it is. */
export interface UpdateScheduleBlockRequest {
  day?: ScheduleDay
  start?: string
  end?: string
  active?: boolean
}

/** A weekday without attention (BR-14), as GET /api/v1/admin/closed-days returns it. */
export interface AdminClosedDay {
  id: string
  /** America/Guayaquil date, for example 2027-01-01. */
  date: string
  /** Empty when the administrator wrote none. */
  description: string
}

/** Body of POST /api/v1/admin/closed-days. */
export interface CreateClosedDayRequest {
  date: string
  description?: string
}

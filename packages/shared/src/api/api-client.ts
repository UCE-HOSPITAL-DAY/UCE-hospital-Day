import type {
  AdminAppointmentFilter,
  AdminAppointmentPage,
  AdminCareUnit,
  AdminCareUnitPage,
  AdminClosedDay,
  AdminProfessional,
  AdminProfessionalPage,
  AppointmentHistory,
  AppointmentSummary,
  AttendanceOutcome,
  BookAppointmentRequest,
  BookedAppointment,
  CareUnit,
  CheckoutSession,
  CreateClosedDayRequest,
  NewScheduleBlockRequest,
  Professional,
  ProfessionalAvailability,
  ScheduleBlock,
  UpdateCareUnitRequest,
  UpdateProfessionalRequest,
  UpdateScheduleBlockRequest,
  UserProfile,
} from '../models'
import type { ClosedDayNotice } from '../models/closed-day'
import { createHttpClient } from './http-client'
import type { ApiClientOptions } from './http-client'

export interface HealthStatus {
  status: string
}

/** The API endpoints shared by web, desktop and mobile. */
export function createApiClient(options: ApiClientOptions) {
  const http = createHttpClient(options)

  return {
    /** GET /health (public). */
    async getHealth(): Promise<HealthStatus> {
      const response = await http.get<HealthStatus>('/health')
      return response.data
    },
    /** GET /api/v1/auth/me (needs a valid access token). */
    async getCurrentUser(): Promise<UserProfile> {
      const response = await http.get<UserProfile>('/api/v1/auth/me')
      return response.data
    },
    /** GET /api/v1/units (public): active healthcare units. */
    async getCareUnits(): Promise<CareUnit[]> {
      const response = await http.get<CareUnit[]>('/api/v1/units')
      return response.data
    },
    /** GET /api/v1/units/{careUnitId}/professionals (PATIENT role): active professionals of a unit. */
    async getProfessionals(careUnitId: string): Promise<Professional[]> {
      const response = await http.get<Professional[]>(
        `/api/v1/units/${encodeURIComponent(careUnitId)}/professionals`,
      )
      return response.data
    },
    /** GET /api/v1/professionals/{professionalId}/availability (PATIENT role): free 15-minute slots. */
    async getProfessionalAvailability(professionalId: string): Promise<ProfessionalAvailability> {
      const response = await http.get<ProfessionalAvailability>(
        `/api/v1/professionals/${encodeURIComponent(professionalId)}/availability`,
      )
      return response.data
    },
    /**
     * GET /api/v1/closed-days (PATIENT role): date and description of the closed days between two
     * America/Guayaquil dates (yyyy-MM-dd), both included.
     */
    async getClosedDayNotices(from: string, to: string): Promise<ClosedDayNotice[]> {
      const response = await http.get<ClosedDayNotice[]>('/api/v1/closed-days', { params: { from, to } })
      return response.data
    },
    /** POST /api/v1/appointments (PATIENT role): books a slot; the server decides the billing. */
    async bookAppointment(request: BookAppointmentRequest): Promise<BookedAppointment> {
      const response = await http.post<BookedAppointment>('/api/v1/appointments', request)
      return response.data
    },
    /** GET /api/v1/appointments/me (PATIENT role): one page of the patient's own appointments. */
    async getMyAppointments(page: number, size: number): Promise<AppointmentHistory> {
      const response = await http.get<AppointmentHistory>('/api/v1/appointments/me', {
        params: { page, size },
      })
      return response.data
    },
    async cancelAppointment(appointmentId: string): Promise<void> {
      await http.patch(`/api/v1/appointments/${encodeURIComponent(appointmentId)}/cancel`)
    },
    /**
     * PATCH /api/v1/appointments/{appointmentId}/cancel as ADMIN: cancels an active appointment for the
     * hospital, with the reason the administrator writes (1 to 500 characters).
     */
    async cancelAppointmentAsAdmin(appointmentId: string, reason: string): Promise<void> {
      await http.patch(`/api/v1/appointments/${encodeURIComponent(appointmentId)}/cancel`, { reason })
    },
    async rescheduleAppointment(appointmentId: string, slotStart: string): Promise<void> {
      await http.patch(`/api/v1/appointments/${encodeURIComponent(appointmentId)}/reschedule`, { slotStart })
    },
    /** POST /api/v1/payments/checkout (PATIENT role): creates the Stripe Checkout of a held appointment. */
    async createCheckout(appointmentId: string): Promise<CheckoutSession> {
      const response = await http.post<CheckoutSession>('/api/v1/payments/checkout', {
        appointmentId,
      })
      return response.data
    },
    /**
     * GET /api/v1/professionals/me/appointments (PROFESSIONAL role): the signed-in professional's
     * appointments of an America/Guayaquil day (yyyy-MM-dd), in start order.
     */
    async getMyAgenda(date: string): Promise<AppointmentSummary[]> {
      const response = await http.get<AppointmentSummary[]>('/api/v1/professionals/me/appointments', {
        params: { date },
      })
      return response.data
    },
    /**
     * PATCH /api/v1/appointments/{appointmentId}/status (PROFESSIONAL role): records a final attendance
     * result; only the assigned professional may do it, and the server checks the time (BR-17).
     */
    async recordAttendance(appointmentId: string, status: AttendanceOutcome): Promise<AppointmentSummary> {
      const response = await http.patch<AppointmentSummary>(
        `/api/v1/appointments/${encodeURIComponent(appointmentId)}/status`,
        { status },
      )
      return response.data
    },
    /** GET /api/v1/admin/units (ADMIN role): one page of the care units, active or not, with their tariff. */
    async getAdminCareUnits(page: number, size: number): Promise<AdminCareUnitPage> {
      const response = await http.get<AdminCareUnitPage>('/api/v1/admin/units', { params: { page, size } })
      return response.data
    },
    /** PATCH /api/v1/admin/units/{careUnitId} (ADMIN role): changes only the fields that are sent. */
    async updateCareUnit(careUnitId: string, changes: UpdateCareUnitRequest): Promise<AdminCareUnit> {
      const response = await http.patch<AdminCareUnit>(
        `/api/v1/admin/units/${encodeURIComponent(careUnitId)}`,
        changes,
      )
      return response.data
    },
    /** GET /api/v1/admin/professionals (ADMIN role): one page of the professionals, active or not. */
    async getAdminProfessionals(page: number, size: number): Promise<AdminProfessionalPage> {
      const response = await http.get<AdminProfessionalPage>('/api/v1/admin/professionals', {
        params: { page, size },
      })
      return response.data
    },
    /** PATCH /api/v1/admin/professionals/{professionalId} (ADMIN role): changes only the fields that are sent. */
    async updateProfessional(professionalId: string, changes: UpdateProfessionalRequest): Promise<AdminProfessional> {
      const response = await http.patch<AdminProfessional>(
        `/api/v1/admin/professionals/${encodeURIComponent(professionalId)}`,
        changes,
      )
      return response.data
    },
    /** GET /api/v1/admin/appointments (ADMIN role): one page of the appointments that match the filter. */
    async getAdminAppointments(
      filter: AdminAppointmentFilter,
      page: number,
      size: number,
    ): Promise<AdminAppointmentPage> {
      const response = await http.get<AdminAppointmentPage>('/api/v1/admin/appointments', {
        params: { ...filter, page, size },
      })
      return response.data
    },
    /** GET /api/v1/admin/closed-days (ADMIN role): every registered closed day. */
    async getClosedDays(): Promise<AdminClosedDay[]> {
      const response = await http.get<AdminClosedDay[]>('/api/v1/admin/closed-days')
      return response.data
    },
    /** POST /api/v1/admin/closed-days (ADMIN role): registers a weekday without attention. */
    async createClosedDay(request: CreateClosedDayRequest): Promise<AdminClosedDay> {
      const response = await http.post<AdminClosedDay>('/api/v1/admin/closed-days', request)
      return response.data
    },
    /** DELETE /api/v1/admin/closed-days/{closedDayId} (ADMIN role): only before the day starts. */
    async removeClosedDay(closedDayId: string): Promise<void> {
      await http.delete(`/api/v1/admin/closed-days/${encodeURIComponent(closedDayId)}`)
    },
    /** GET /api/v1/admin/professionals/{professionalId}/schedules (ADMIN role): the weekly blocks, active or not. */
    async getProfessionalSchedules(professionalId: string): Promise<ScheduleBlock[]> {
      const response = await http.get<ScheduleBlock[]>(
        `/api/v1/admin/professionals/${encodeURIComponent(professionalId)}/schedules`,
      )
      return response.data
    },
    /** POST /api/v1/admin/professionals/{professionalId}/schedules (ADMIN role): adds an active block. */
    async createSchedule(professionalId: string, request: NewScheduleBlockRequest): Promise<ScheduleBlock> {
      const response = await http.post<ScheduleBlock>(
        `/api/v1/admin/professionals/${encodeURIComponent(professionalId)}/schedules`,
        request,
      )
      return response.data
    },
    /** PATCH /api/v1/admin/schedules/{scheduleId} (ADMIN role): changes only the fields that are sent. */
    async updateSchedule(scheduleId: string, changes: UpdateScheduleBlockRequest): Promise<ScheduleBlock> {
      const response = await http.patch<ScheduleBlock>(
        `/api/v1/admin/schedules/${encodeURIComponent(scheduleId)}`,
        changes,
      )
      return response.data
    },
  }
}

export type ApiClient = ReturnType<typeof createApiClient>
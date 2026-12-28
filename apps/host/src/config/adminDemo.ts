import type { AppointmentStatus } from '@uce/shared'

export interface AdminIndicator {
  label: string
  value: string
}

export interface AdminAppointmentRow {
  id: string
  patient: string
  service: string
  time: string
  status: AppointmentStatus
}

/** Shown under every indicator: the values are fixed and do not come from real appointments. */
export const demoDataCaption = 'Datos de demostración'

export const adminIndicators: AdminIndicator[] = [
  { label: 'Citas del período', value: '100' },
  { label: 'Tasa de asistencia', value: '70%' },
  { label: 'Cancelaciones', value: '20%' },
]

/** Synthetic rows only, so no patient data reaches the panel. */
export const adminAppointments: AdminAppointmentRow[] = [
  { id: 'demo-1', patient: 'Paciente Demo 1', service: 'Medicina general', time: '10:00', status: 'ATTENDED' },
  { id: 'demo-2', patient: 'Paciente Demo 2', service: 'Medicina general', time: '10:15', status: 'CONFIRMED' },
  { id: 'demo-3', patient: 'Paciente Demo 3', service: 'Medicina general', time: '10:30', status: 'CONFIRMED' },
]

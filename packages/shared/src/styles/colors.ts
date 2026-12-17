export const colors = {
  primaryBlue: '#163269',
  darkBlue: '#0F2450',
  institutionalGold: '#AC9D68',
  actionBlue: '#0B6BCB',
  lightBlue: '#E8EDF6',
  background: '#F5F6F8',
  surface: '#FFFFFF',
  textPrimary: '#1F2937',
  textSecondary: '#5B6475',
} as const

export const appointmentStatusColors = {
  PENDING: { background: '#FFF4D6', text: '#7A4B00' },
  CONFIRMED: { background: '#E8EDF6', text: '#163269' },
  ATTENDED: { background: '#1E7B4F', text: '#FFFFFF' },
  NO_SHOW: { background: '#5B6475', text: '#FFFFFF' },
  CANCELLED: { background: '#B42318', text: '#FFFFFF' },
} as const

export type ColorToken = keyof typeof colors
export type AppointmentStatus = keyof typeof appointmentStatusColors
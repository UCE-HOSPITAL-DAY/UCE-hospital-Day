import { appointmentStatusColors } from '@uce/shared'
import type { AppointmentStatus } from '@uce/shared'
import { BlockIcon, CancelIcon, CheckCircleIcon, ClockIcon, EventIcon } from '../components/shell/icons'

export const appointmentStatusPresentation = {
  PENDING: { label: 'Pendiente', icon: ClockIcon },
  CONFIRMED: { label: 'Confirmada', icon: EventIcon },
  ATTENDED: { label: 'Atendida', icon: CheckCircleIcon },
  NO_SHOW: { label: 'Ausente', icon: BlockIcon },
  CANCELLED: { label: 'Cancelada', icon: CancelIcon },
} as const satisfies Record<AppointmentStatus, { label: string; icon: typeof ClockIcon }>

export { appointmentStatusColors }

import type { ElementType } from 'react'
import { ClockIcon, EventIcon, SearchIcon } from '../components/shell/icons'
import { activeAppointmentLimit } from '../utils/appointment-summary'

interface HomeNotice {
  kicker: string
  title: string
  text: string
  action?: { label: string; to: string }
}

interface QuickAccess {
  label: string
  icon: ElementType
  to?: string
}

export const homeSubtitle = 'Consulta tus citas y encuentra los servicios disponibles.'

export const homeNotices: HomeNotice[] = [
  {
    kicker: 'Reserva rápida',
    title: 'Agenda tu cita en menos de 2 minutos',
    text: 'Elige el servicio, el profesional y un horario libre.',
    action: { label: 'Agendar cita', to: '/patient' },
  },
  {
    kicker: 'Sin costo',
    title: 'Gratis para estudiantes activos',
    text: 'Si eres estudiante activo de la UCE, tus citas no tienen costo.',
  },
  {
    kicker: 'Tus citas',
    title: `Hasta ${activeAppointmentLimit} citas activas`,
    text: 'Puedes cambiarlas hasta 30 minutos antes del inicio.',
  },
]

export const quickAccess: QuickAccess[] = [
  { label: 'Agendar cita', icon: EventIcon, to: '/patient' },
  { label: 'Mis citas', icon: ClockIcon, to: '/appointments' },
  { label: 'Buscar información', icon: SearchIcon },
]

export const quotaLabel = 'Tu cupo'
export const quotaCaption = 'Citas activas. Son gratis para estudiantes activos de la UCE.'
export const noUpcomingMessage = 'No tienes citas próximas. Agenda una desde "Agendar cita".'
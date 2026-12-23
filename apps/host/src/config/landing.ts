import type { ElementType } from 'react'
import { CheckCircleIcon, ShieldIcon, UsersIcon } from '../components/shell/icons'

interface Feature {
  title: string
  text: string
}

export const landingNav = [
  { label: 'Servicios', href: '#servicios' },
  { label: 'Cómo funciona', href: '#como-funciona' },
  { label: 'Horarios', href: '#horarios' },
  { label: 'Contacto', href: '#contacto' },
]

export const careUnits: (Feature & { icon: ElementType })[] = [
  { title: 'Medicina General', text: 'Control, diagnóstico y seguimiento de tu salud.', icon: UsersIcon },
  { title: 'Odontología', text: 'Prevención y cuidado de tu salud bucal.', icon: ShieldIcon },
  { title: 'Psicología', text: 'Acompañamiento para tu bienestar emocional.', icon: CheckCircleIcon },
]

export const bookingSteps: Feature[] = [
  {
    title: 'Crea tu cuenta',
    text: 'Regístrate con un correo válido y verifícalo. Si eres estudiante activo, tus citas no tienen costo.',
  },
  {
    title: 'Elige tu horario',
    text: 'Selecciona el servicio, el profesional y uno de los horarios libres.',
  },
  {
    title: 'Consulta tus citas',
    text: 'Revisa tus citas próximas y tu historial en cualquier momento desde tu cuenta.',
  },
]

export const keyFacts = [
  { value: '15 min', label: 'dura cada cita' },
  { value: '30 min', label: 'antes del inicio para reprogramar o cancelar' },
  { value: '$0', label: 'para estudiantes activos de la UCE' },
]

export const schedule = { days: 'Lunes a viernes', hours: '07:30 a 16:00', timezone: 'Hora de Guayaquil' }

export const contactLines = ['[CORREO INSTITUCIONAL DE CONTACTO]', '[TELÉFONO]', '[DIRECCIÓN]']

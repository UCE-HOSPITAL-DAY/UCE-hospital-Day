import { cleanup, render, screen } from '@testing-library/react'
import type { ReactNode } from 'react'
import { MemoryRouter } from 'react-router-dom'
import { ThemeProvider } from '@mui/material'
import { afterEach, describe, expect, it } from 'vitest'
import type { AppointmentStatus } from '@uce/shared'
import NoticeBanner from '../components/ui/NoticeBanner'
import QuickAccessCard from '../components/ui/QuickAccessCard'
import StatusBadge from '../components/ui/StatusBadge'
import { EventIcon } from '../components/shell/icons'
import { theme } from '../styles/theme'

afterEach(cleanup)

const renderUi = (ui: ReactNode) =>
  render(
    <ThemeProvider theme={theme}>
      <MemoryRouter>{ui}</MemoryRouter>
    </ThemeProvider>,
  )

describe('StatusBadge', () => {
  it.each([
    ['PENDING', 'Pendiente'],
    ['CONFIRMED', 'Confirmada'],
    ['ATTENDED', 'Atendida'],
    ['NO_SHOW', 'Ausente'],
    ['CANCELLED', 'Cancelada'],
  ] as [AppointmentStatus, string][])('shows %s as "%s" with an icon', (status, label) => {
    const { container } = renderUi(<StatusBadge status={status} />)
    expect(screen.getByText(label)).toBeTruthy()
    expect(container.querySelector('svg')).not.toBeNull()
  })
})

describe('QuickAccessCard', () => {
  it('links to its destination when available', () => {
    renderUi(<QuickAccessCard icon={EventIcon} label="Agendar cita" to="/patient" />)
    expect(screen.getByRole('link', { name: /Agendar cita/ }).getAttribute('href')).toBe('/patient')
  })

  it('is disabled and marked "Próximamente" without a destination', () => {
    renderUi(<QuickAccessCard icon={EventIcon} label="Buscar información" />)
    expect(screen.queryByRole('link')).toBeNull()
    expect(screen.getByText('Próximamente')).toBeTruthy()
  })
})

describe('NoticeBanner', () => {
  it('shows the kicker, the title and the text', () => {
    renderUi(
      <NoticeBanner kicker="Aviso" title="Reserva tu próxima cita">
        Elige servicio, profesional y horario.
      </NoticeBanner>,
    )
    expect(screen.getByRole('region', { name: 'Reserva tu próxima cita' })).toBeTruthy()
    expect(screen.getByText('Aviso')).toBeTruthy()
    expect(screen.getByText('Elige servicio, profesional y horario.')).toBeTruthy()
    expect(screen.queryByRole('link')).toBeNull()
  })

  it('shows the optional action as a link', () => {
    renderUi(<NoticeBanner kicker="Aviso" title="Reserva" action={{ label: 'Agendar cita', to: '/patient' }} />)
    expect(screen.getByRole('link', { name: 'Agendar cita' }).getAttribute('href')).toBe('/patient')
  })
})

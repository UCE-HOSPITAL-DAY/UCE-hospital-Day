import { cleanup, render, screen } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, describe, expect, it } from 'vitest'
import type { AppointmentSummary } from '@uce/shared'
import NextAppointmentCard from '../components/appointments/NextAppointmentCard'
import type { AppointmentNames } from '../hooks/useAppointmentNames'
import { theme } from '../styles/theme'

const appointment: AppointmentSummary = {
  appointmentId: 'appt-1',
  professionalId: 'pro-1',
  careUnitId: 'unit-1',
  start: '2027-03-01T14:00:00Z',
  end: '2027-03-01T14:15:00Z',
  status: 'CONFIRMED',
  billingMode: 'FREE_STUDENT',
}

function renderCard(names: AppointmentNames = {}) {
  render(
    <ThemeProvider theme={theme}>
      <MemoryRouter>
        <NextAppointmentCard appointment={appointment} names={names} />
      </MemoryRouter>
    </ThemeProvider>,
  )
}

afterEach(cleanup)

describe('next appointment card', () => {
  it('shows the day, the time in Guayaquil, the names and the status', () => {
    renderCard({ serviceName: 'Psicología', professionalName: 'Ps. Elena Torres' })

    expect(screen.getByText('lunes, 1 de marzo de 2027')).toBeTruthy()
    expect(screen.getByText('09:00 – 09:15')).toBeTruthy()
    expect(screen.getByText('Psicología')).toBeTruthy()
    expect(screen.getByText('Ps. Elena Torres')).toBeTruthy()
    expect(screen.getByText('Confirmada')).toBeTruthy()
  })

  it('leaves out the names that are not known', () => {
    renderCard()

    expect(screen.getByText('09:00 – 09:15')).toBeTruthy()
    expect(screen.queryByText('Psicología')).toBeNull()
  })

  it('links to the list of appointments', () => {
    renderCard()

    expect(screen.getByRole('link', { name: 'Gestionar citas' }).getAttribute('href')).toBe('/appointments')
  })
})
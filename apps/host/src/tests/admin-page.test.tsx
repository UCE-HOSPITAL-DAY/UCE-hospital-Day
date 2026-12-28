import { cleanup, render, screen, within } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, describe, expect, it } from 'vitest'
import AdminPage from '../pages/AdminPage'
import { theme } from '../styles/theme'

afterEach(cleanup)

function renderAdminPage() {
  render(
    <ThemeProvider theme={theme}>
      <AdminPage />
    </ThemeProvider>,
  )
}

describe('admin summary home', () => {
  it('shows the title of the approved design', () => {
    renderAdminPage()
    expect(screen.getByRole('heading', { level: 1, name: 'Panel administrativo' })).toBeTruthy()
    expect(screen.getByText('Resumen de operaciones')).toBeTruthy()
  })

  it.each([
    ['Citas del período', '100'],
    ['Tasa de asistencia', '70%'],
    ['Cancelaciones', '20%'],
  ])('shows the indicator "%s" with the value %s', (label, value) => {
    renderAdminPage()
    expect(screen.getByText(label)).toBeTruthy()
    expect(screen.getByText(value)).toBeTruthy()
  })

  it('marks every indicator as demonstration data', () => {
    renderAdminPage()
    expect(screen.getAllByText('Datos de demostración')).toHaveLength(3)
  })

  it('lists only synthetic appointments, each with its status', () => {
    renderAdminPage()
    const rows = within(screen.getByRole('table', { name: 'Citas registradas' })).getAllByRole('row').slice(1)

    expect(rows.map((row) => within(row).getAllByRole('cell')[0].textContent)).toEqual([
      'Paciente Demo 1',
      'Paciente Demo 2',
      'Paciente Demo 3',
    ])
    expect(within(rows[0]).getByText('Atendida')).toBeTruthy()
    expect(within(rows[1]).getByText('Confirmada')).toBeTruthy()
  })
})

import { cleanup, render, screen } from '@testing-library/react'
import { ThemeProvider } from '@mui/material'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import ClosedDayNotices from '../components/booking/ClosedDayNotices'
import { theme } from '../styles/theme'

const apiClient = vi.hoisted(() => ({ getClosedDayNotices: vi.fn() }))

vi.mock('../api/client', () => ({ apiClient }))

function renderNotices() {
  return render(
    <ThemeProvider theme={theme}>
      <ClosedDayNotices />
    </ThemeProvider>,
  )
}

beforeEach(() => {
  // 2026-12-31 at 10:00 in Guayaquil (UTC-5): the booking window covers 31 December and 1 January.
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2026-12-31T15:00:00Z'))
  apiClient.getClosedDayNotices.mockReset()
})
afterEach(() => {
  vi.useRealTimers()
  cleanup()
})

describe('closed day notices on the booking page', () => {
  it('asks for the closed days of today and tomorrow in Guayaquil and explains each one', async () => {
    apiClient.getClosedDayNotices.mockResolvedValue([{ date: '2027-01-01', description: 'Año Nuevo' }])
    renderNotices()

    expect(await screen.findByText('El viernes, 1 de enero no hay atención (Año Nuevo).')).toBeTruthy()
    expect(apiClient.getClosedDayNotices).toHaveBeenCalledWith('2026-12-31', '2027-01-01')
  })

  it('leaves out the parentheses when the closed day has no description', async () => {
    apiClient.getClosedDayNotices.mockResolvedValue([{ date: '2027-01-01', description: '' }])
    renderNotices()

    expect(await screen.findByText('El viernes, 1 de enero no hay atención.')).toBeTruthy()
  })

  it('shows nothing when no day is closed or the request fails', async () => {
    apiClient.getClosedDayNotices.mockResolvedValue([])
    const { container } = renderNotices()
    await vi.waitFor(() => expect(apiClient.getClosedDayNotices).toHaveBeenCalled())
    expect(container.textContent).toBe('')

    cleanup()
    apiClient.getClosedDayNotices.mockRejectedValue(new Error('offline'))
    const failed = renderNotices()
    await vi.waitFor(() => expect(apiClient.getClosedDayNotices).toHaveBeenCalledTimes(2))
    expect(failed.container.textContent).toBe('')
  })
})

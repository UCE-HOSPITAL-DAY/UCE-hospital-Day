import { renderHook, waitFor } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useAppointmentNames } from '../hooks/useAppointmentNames'

const apiClient = vi.hoisted(() => ({ getCareUnits: vi.fn(), getProfessionals: vi.fn() }))

vi.mock('../api/client', () => ({ apiClient }))

const unit = { id: 'unit-1', name: 'Psicología', description: '', type: 'PSYCHOLOGY' }
const professional = { id: 'pro-1', careUnitId: 'unit-1', displayName: 'Ps. Elena Torres' }

beforeEach(() => {
  apiClient.getCareUnits.mockReset().mockResolvedValue([unit])
  apiClient.getProfessionals.mockReset().mockResolvedValue([professional])
})

describe('useAppointmentNames', () => {
  it('finds the names of the unit and the professional of an appointment', async () => {
    const { result } = renderHook(() => useAppointmentNames('unit-1', 'pro-1'))

    await waitFor(() =>
      expect(result.current).toEqual({ serviceName: 'Psicología', professionalName: 'Ps. Elena Torres' }),
    )
    expect(apiClient.getProfessionals).toHaveBeenCalledWith('unit-1')
  })

  it('leaves out a name that the catalog no longer lists', async () => {
    apiClient.getProfessionals.mockResolvedValue([])
    const { result } = renderHook(() => useAppointmentNames('unit-1', 'pro-1'))

    await waitFor(() => expect(result.current.serviceName).toBe('Psicología'))
    expect(result.current.professionalName).toBeUndefined()
  })

  it('returns no names when the catalog cannot be read', async () => {
    apiClient.getCareUnits.mockRejectedValue(new Error('offline'))
    const { result } = renderHook(() => useAppointmentNames('unit-1', 'pro-1'))

    await waitFor(() => expect(apiClient.getCareUnits).toHaveBeenCalled())
    expect(result.current).toEqual({})
  })

  it('does not ask the catalog when there is no appointment', () => {
    const { result } = renderHook(() => useAppointmentNames(undefined, undefined))

    expect(result.current).toEqual({})
    expect(apiClient.getCareUnits).not.toHaveBeenCalled()
  })
})
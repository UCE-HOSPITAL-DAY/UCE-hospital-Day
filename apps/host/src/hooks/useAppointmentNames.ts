import { useEffect, useState } from 'react'
import { apiClient } from '../api/client'

export interface AppointmentNames {
  serviceName?: string
  professionalName?: string
}

interface LoadedNames {
  key: string
  names: AppointmentNames
}

export function useAppointmentNames(careUnitId?: string, professionalId?: string): AppointmentNames {
  const [loaded, setLoaded] = useState<LoadedNames | null>(null)
  const key = `${careUnitId}:${professionalId}`

  useEffect(() => {
    if (!careUnitId) return
    let active = true
    Promise.all([apiClient.getCareUnits(), apiClient.getProfessionals(careUnitId)])
      .then(([units, professionals]) => {
        if (!active) return
        setLoaded({
          key,
          names: {
            serviceName: units.find((unit) => unit.id === careUnitId)?.name,
            professionalName: professionals.find((professional) => professional.id === professionalId)?.displayName,
          },
        })
      })
      .catch(() => undefined)
    return () => {
      active = false
    }
  }, [careUnitId, professionalId, key])

  return loaded?.key === key ? loaded.names : {}
}
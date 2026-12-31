import { useEffect, useState } from 'react'
import type { ClosedDayNotice } from '@uce/shared'
import { apiClient } from '../api/client'

interface LoadedNotices {
  key: string
  notices: ClosedDayNotice[]
}

/**
 * The closed days between two dates (yyyy-MM-dd), both included. The notice only informs the patient,
 * so a failed request shows no notice instead of an error.
 */
export function useClosedDayNotices(from: string, to: string): ClosedDayNotice[] {
  const [loaded, setLoaded] = useState<LoadedNotices | null>(null)
  const key = `${from}:${to}`

  useEffect(() => {
    let active = true
    apiClient
      .getClosedDayNotices(from, to)
      .then((notices) => {
        if (active) setLoaded({ key, notices })
      })
      .catch(() => undefined)
    return () => {
      active = false
    }
  }, [from, to, key])

  return loaded?.key === key ? loaded.notices : []
}

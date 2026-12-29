import { useEffect, useState } from 'react'

const refreshMilliseconds = 1_000

/** The current time, refreshed every second while the component is shown. */
export function useNow(): Date {
  const [now, setNow] = useState(() => new Date())

  useEffect(() => {
    const timer = setInterval(() => setNow(new Date()), refreshMilliseconds)
    return () => clearInterval(timer)
  }, [])

  return now
}

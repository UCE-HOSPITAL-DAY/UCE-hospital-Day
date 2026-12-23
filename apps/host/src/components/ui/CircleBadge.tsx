import type { ReactNode } from 'react'
import { Box } from '@mui/material'

interface CircleBadgeProps {
  size?: number
  filled?: boolean
  children: ReactNode
}

export default function CircleBadge({ size = 56, filled = false, children }: CircleBadgeProps) {
  return (
    <Box
      aria-hidden
      sx={{
        width: size,
        height: size,
        flexShrink: 0,
        borderRadius: '50%',
        display: 'grid',
        placeItems: 'center',
        fontWeight: 700,
        fontSize: 18,
        bgcolor: filled ? 'primary.main' : 'primary.light',
        color: filled ? 'common.white' : 'primary.main',
      }}
    >
      {children}
    </Box>
  )
}

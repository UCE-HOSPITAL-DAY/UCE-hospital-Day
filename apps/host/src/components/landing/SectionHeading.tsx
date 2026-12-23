import type { ReactNode } from 'react'
import { Box, Typography } from '@mui/material'

interface SectionHeadingProps {
  id?: string
  children: ReactNode
}

export default function SectionHeading({ id, children }: SectionHeadingProps) {
  return (
    <Box sx={{ display: 'flex', alignItems: 'center', gap: 1.5, mb: 3 }}>
      <Box aria-hidden sx={{ width: 5, height: 30, borderRadius: 0.25, bgcolor: 'secondary.main' }} />
      <Typography id={id} variant="h2" component="h2" color="primary" sx={{ fontSize: 28 }}>
        {children}
      </Typography>
    </Box>
  )
}

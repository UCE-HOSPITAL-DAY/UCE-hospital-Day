import type { ReactNode } from 'react'
import { Paper, Typography } from '@mui/material'

interface FeatureCardProps {
  leading: ReactNode
  title: string
  text: string
}

export default function FeatureCard({ leading, title, text }: FeatureCardProps) {
  return (
    <Paper variant="outlined" sx={{ p: 3, display: 'flex', flexDirection: 'column', gap: 1.5 }}>
      {leading}
      <Typography variant="h3" component="h3" color="primary">
        {title}
      </Typography>
      <Typography color="text.secondary">{text}</Typography>
    </Paper>
  )
}

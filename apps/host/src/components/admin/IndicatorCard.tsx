import { Paper, Typography } from '@mui/material'
import { typography } from '@uce/shared'

interface IndicatorCardProps {
  label: string
  value: string
  caption: string
}

export default function IndicatorCard({ label, value, caption }: IndicatorCardProps) {
  return (
    <Paper variant="outlined" sx={{ p: 3, display: 'flex', flexDirection: 'column', gap: 1 }}>
      <Typography sx={{ fontSize: typography.fontSize.body, fontWeight: 600 }}>{label}</Typography>
      <Typography color="primary" sx={{ fontSize: typography.fontSize.pageTitle, fontWeight: 700 }}>
        {value}
      </Typography>
      <Typography variant="body2" color="text.secondary">
        {caption}
      </Typography>
    </Paper>
  )
}

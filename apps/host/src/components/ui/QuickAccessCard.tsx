import type { ElementType } from 'react'
import { Chip, Paper, Typography } from '@mui/material'
import { Link } from 'react-router-dom'
import { typography } from '@uce/shared'
import CircleBadge from './CircleBadge'

interface QuickAccessCardProps {
  icon: ElementType
  label: string
  to?: string
}

export default function QuickAccessCard({ icon: Icon, label, to }: QuickAccessCardProps) {
  const available = to !== undefined

  return (
    <Paper
      variant="outlined"
      {...(available ? { component: Link, to } : { 'aria-disabled': true })}
      sx={{
        p: 2.5,
        minHeight: 160,
        display: 'flex',
        flexDirection: 'column',
        alignItems: 'center',
        justifyContent: 'center',
        gap: 1.5,
        textAlign: 'center',
        textDecoration: 'none',
        color: 'info.main',
        opacity: available ? 1 : 0.6,
        ...(available && { '&:hover': { borderColor: 'info.main', boxShadow: 1 } }),
      }}
    >
      <CircleBadge size={64}>
        <Icon fontSize="large" />
      </CircleBadge>
      <Typography component="span" sx={{ fontSize: typography.fontSize.cardTitle, fontWeight: 600 }}>
        {label}
      </Typography>
      {!available && <Chip size="small" label="Próximamente" />}
    </Paper>
  )
}

import type { ReactNode } from 'react'
import { Box, Button, Typography } from '@mui/material'
import { Link } from 'react-router-dom'

interface NoticeBannerAction {
  label: string
  to: string
}

interface NoticeBannerProps {
  kicker: string
  title: string
  children?: ReactNode
  action?: NoticeBannerAction
}

export default function NoticeBanner({ kicker, title, children, action }: NoticeBannerProps) {
  return (
    <Box
      component="section"
      aria-label={title}
      sx={{
        bgcolor: 'primary.main',
        color: 'primary.contrastText',
        borderRadius: 2,
        p: { xs: 3, md: 4 },
        display: 'flex',
        flexDirection: 'column',
        alignItems: 'flex-start',
        gap: 1.5,
      }}
    >
      <Typography variant="caption" sx={{ fontWeight: 700, letterSpacing: 1.2, textTransform: 'uppercase' }}>
        {kicker}
      </Typography>
      <Typography variant="h2" component="h2" sx={{ color: 'inherit' }}>
        {title}
      </Typography>
      {children && <Typography>{children}</Typography>}
      {action && (
        <Button component={Link} to={action.to} variant="contained" color="secondary" sx={{ mt: 1 }}>
          {action.label}
        </Button>
      )}
    </Box>
  )
}

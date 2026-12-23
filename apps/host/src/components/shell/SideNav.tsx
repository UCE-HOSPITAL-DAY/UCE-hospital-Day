import { Box, List, ListItemButton, ListItemIcon, ListItemText, Typography } from '@mui/material'
import { alpha } from '@mui/material/styles'
import { NavLink } from 'react-router-dom'
import type { NavItem } from './types'

interface SideNavProps {
  items: NavItem[]
  onNavigate?: () => void
}

export default function SideNav({ items, onNavigate }: SideNavProps) {
  return (
    <Box component="nav" aria-label="Principal" sx={{ bgcolor: 'primary.dark', color: 'common.white', height: '100%' }}>
      <Typography variant="h2" sx={{ px: 3, pt: 3, pb: 1.5, fontWeight: 700 }}>
        Menú
      </Typography>
      <List disablePadding>
        {items.map(({ to, label, icon: Icon }) => (
          <ListItemButton
            key={to}
            component={NavLink}
            to={to}
            end={to === '/'}
            onClick={onNavigate}
            sx={(theme) => ({
              minHeight: 48,
              px: 3,
              gap: 2,
              borderRadius: 0,
              '&:hover': { bgcolor: alpha(theme.palette.common.white, 0.08) },
              '&.active': { bgcolor: 'info.main', fontWeight: 600, '&:hover': { bgcolor: 'info.main' } },
            })}
          >
            <ListItemIcon sx={{ minWidth: 0, color: 'inherit' }}>
              <Icon />
            </ListItemIcon>
            <ListItemText primary={label} />
          </ListItemButton>
        ))}
      </List>
    </Box>
  )
}

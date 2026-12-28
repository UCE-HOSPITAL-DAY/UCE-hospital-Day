import { Box, Chip, List, ListItemButton, ListItemIcon, ListItemText, Typography } from '@mui/material'
import { alpha } from '@mui/material/styles'
import { NavLink } from 'react-router-dom'
import type { NavItem, UpcomingNavItem } from './types'

interface SideNavProps {
  items: NavItem[]
  /** Entries of screens not built yet: visible, but they cannot be opened. */
  upcoming?: UpcomingNavItem[]
  onNavigate?: () => void
}

export default function SideNav({ items, upcoming = [], onNavigate }: SideNavProps) {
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
        {upcoming.map(({ label, icon: Icon }) => (
          <ListItemButton
            key={label}
            disabled
            sx={{ minHeight: 48, px: 3, gap: 2, borderRadius: 0, '&.Mui-disabled': { opacity: 0.75 } }}
          >
            <ListItemIcon sx={{ minWidth: 0, color: 'inherit' }}>
              <Icon />
            </ListItemIcon>
            <ListItemText primary={label} />
            <Chip
              label="Pronto"
              size="small"
              sx={(theme) => ({ color: 'inherit', bgcolor: alpha(theme.palette.common.white, 0.16) })}
            />
          </ListItemButton>
        ))}
      </List>
    </Box>
  )
}

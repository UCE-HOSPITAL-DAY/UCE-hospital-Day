import { useState } from 'react'
import type { ReactNode } from 'react'
import { Box, Drawer, Link, useMediaQuery } from '@mui/material'
import { useTheme } from '@mui/material/styles'
import AppHeader from './AppHeader'
import SideNav from './SideNav'
import { HEADER_HEIGHT, MAIN_CONTENT_ID, SIDEBAR_WIDTH } from './layout'
import type { NavItem, UpcomingNavItem } from './types'

interface AppShellProps {
  items: NavItem[]
  upcoming?: UpcomingNavItem[]
  children: ReactNode
}

export default function AppShell({ items, upcoming, children }: AppShellProps) {
  const theme = useTheme()
  const isDesktop = useMediaQuery(theme.breakpoints.up('md'))
  const [menuOpen, setMenuOpen] = useState(false)
  const closeMenu = () => setMenuOpen(false)

  const drawerPaper = { width: SIDEBAR_WIDTH, border: 0, top: isDesktop ? HEADER_HEIGHT : 0 }

  return (
    <Box sx={{ minHeight: '100vh', bgcolor: 'background.default' }}>
      <Link
        href={`#${MAIN_CONTENT_ID}`}
        sx={{
          position: 'absolute',
          left: 8,
          top: -64,
          zIndex: (t) => t.zIndex.tooltip,
          bgcolor: 'background.paper',
          px: 2,
          py: 1,
          borderRadius: 1,
          '&:focus': { top: 8 },
        }}
      >
        Saltar al contenido
      </Link>
      <AppHeader showMenuButton={!isDesktop} onMenuClick={() => setMenuOpen(true)} />
      <Box sx={{ display: 'flex' }}>
        <Drawer
          variant={isDesktop ? 'permanent' : 'temporary'}
          open={isDesktop || menuOpen}
          onClose={closeMenu}
          ModalProps={{ keepMounted: false }}
          sx={{
            width: isDesktop ? SIDEBAR_WIDTH : 0,
            flexShrink: 0,
            zIndex: isDesktop ? undefined : (t) => t.zIndex.drawer + 2,
          }}
          slotProps={{ paper: { sx: drawerPaper } }}
        >
          <SideNav items={items} upcoming={upcoming} onNavigate={closeMenu} />
        </Drawer>
        <Box
          component="main"
          id={MAIN_CONTENT_ID}
          tabIndex={-1}
          sx={{ flex: 1, minWidth: 0, p: { xs: 2, md: 4 }, outline: 'none' }}
        >
          {children}
        </Box>
      </Box>
    </Box>
  )
}

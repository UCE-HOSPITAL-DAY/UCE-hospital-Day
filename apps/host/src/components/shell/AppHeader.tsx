import { AppBar, Box, IconButton, Toolbar } from '@mui/material'
import AuthActions from '../AuthActions'
import BrandMark from './BrandMark'
import { MenuIcon } from './icons'

interface AppHeaderProps {
  showMenuButton: boolean
  onMenuClick: () => void
}

export default function AppHeader({ showMenuButton, onMenuClick }: AppHeaderProps) {
  return (
    <AppBar position="sticky" color="primary" elevation={0} sx={{ zIndex: (theme) => theme.zIndex.drawer + 1 }}>
      <Toolbar sx={{ gap: 2, flexWrap: 'wrap', py: 1 }}>
        {showMenuButton && (
          <IconButton color="inherit" edge="start" aria-label="Abrir menú" onClick={onMenuClick}>
            <MenuIcon />
          </IconButton>
        )}
        <BrandMark />
        <Box sx={{ ml: 'auto' }}>
          <AuthActions />
        </Box>
      </Toolbar>
    </AppBar>
  )
}

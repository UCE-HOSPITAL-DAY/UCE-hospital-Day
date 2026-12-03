import type { ReactNode } from 'react'
import { AppBar, Box, Toolbar, Typography } from '@mui/material'
import AppNav from './AppNav'
import AuthActions from './AuthActions'

interface AppLayoutProps {
  children: ReactNode
}

export default function AppLayout({ children }: AppLayoutProps) {
  return (
    <Box sx={{ minHeight: '100vh', bgcolor: 'background.default' }}>
      <AppBar position="static" color="primary">
        <Toolbar sx={{ flexWrap: 'wrap', gap: 1, py: 1 }}>
          <Typography variant="h6" component="span" sx={{ mr: 3 }}>
            Hospital del Día UCE
          </Typography>
          <AppNav />
           <Box sx={{ ml: 'auto' }}>
             <AuthActions />
              </Box>
        </Toolbar>
      </AppBar>
      <Box component="main" sx={{ p: 3 }}>
        {children}
      </Box>
    </Box>
  )
}
import { Box } from '@mui/material'
import { Outlet } from 'react-router-dom'
import LandingFooter from './LandingFooter'
import LandingHeader from './LandingHeader'

export default function PublicLayout() {
  return (
    <Box sx={{ minHeight: '100vh', bgcolor: 'background.default', scrollBehavior: 'smooth' }}>
      <LandingHeader />
      <Box component="main">
        <Outlet />
      </Box>
      <LandingFooter />
    </Box>
  )
}

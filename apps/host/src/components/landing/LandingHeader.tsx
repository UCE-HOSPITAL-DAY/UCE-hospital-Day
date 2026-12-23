import { AppBar, Box, Button, Container, Toolbar } from '@mui/material'
import { landingNav } from '../../config/landing'
import { useSession } from '../../hooks/useSession'
import AuthActions from '../AuthActions'
import BrandMark from '../shell/BrandMark'

export default function LandingHeader() {
  const { status, signIn } = useSession()

  return (
    <AppBar position="static" color="inherit" elevation={0} sx={{ borderBottom: 1, borderColor: 'divider', color: 'primary.main' }}>
      <Container maxWidth="lg">
        <Toolbar disableGutters sx={{ gap: 1, py: 1 }}>
          <BrandMark />
          <Box component="nav" aria-label="Secciones" sx={{ ml: 'auto', display: { xs: 'none', md: 'flex' }, gap: 0.5 }}>
            {landingNav.map(({ label, href }) => (
              <Button key={href} color="inherit" href={href}>
                {label}
              </Button>
            ))}
          </Box>
          <Box sx={{ ml: { xs: 'auto', md: 1 } }}>
            {status === 'authenticated' ? (
              <AuthActions />
            ) : (
              <Button variant="contained" color="info" sx={{ whiteSpace: 'nowrap' }} onClick={() => void signIn()}>
                Iniciar sesión
              </Button>
            )}
          </Box>
        </Toolbar>
      </Container>
    </AppBar>
  )
}

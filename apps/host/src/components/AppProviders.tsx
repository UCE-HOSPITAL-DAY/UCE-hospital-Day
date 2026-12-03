import type { ReactNode } from 'react'
import { BrowserRouter } from 'react-router-dom'
import { AuthProvider } from 'react-oidc-context'
import { CssBaseline, ThemeProvider } from '@mui/material'
import { oidcSettings } from '../config/oidc'
import { SessionProvider } from '../modules/identity'
import { theme } from '../styles/theme'

interface AppProvidersProps {
  children: ReactNode
}
/** Removes the authorization code from the URL after the sign-in redirect. */
function onSigninCallback() {
  window.history.replaceState({}, document.title, window.location.pathname)
}
export default function AppProviders({ children }: AppProvidersProps) {
  return (
    <ThemeProvider theme={theme}>
      <CssBaseline />
      <AuthProvider {...oidcSettings} onSigninCallback={onSigninCallback}>
      <SessionProvider>
        <BrowserRouter>{children}</BrowserRouter>
      </SessionProvider>
      </AuthProvider>
    </ThemeProvider>
  )
}
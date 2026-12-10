import { useEffect } from 'react'
import type { ReactNode } from 'react'
import { BrowserRouter } from 'react-router-dom'
import { AuthProvider } from 'react-oidc-context'
import { CssBaseline, ThemeProvider } from '@mui/material'
import { userManager } from '../config/oidc'
import { platformAdapter } from '../platform'
import { listenForSignInRedirect } from '../platform/mobile-sign-in'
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
  // On mobile: when the browser returns control to the app, the login process concludes
  useEffect(() => {
    if (platformAdapter.platform !== 'mobile') return
    const handle = listenForSignInRedirect(userManager)
    return () => {
      void handle.then((h) => h.remove())
    }
  }, [])

  return (
    <ThemeProvider theme={theme}>
      <CssBaseline />
      <AuthProvider userManager={userManager} onSigninCallback={onSigninCallback}>
        <SessionProvider>
          <BrowserRouter>{children}</BrowserRouter>
        </SessionProvider>
      </AuthProvider>
    </ThemeProvider>
  )
}
import type { ReactNode } from 'react'
import { BrowserRouter } from 'react-router-dom'
import { AuthProvider } from 'react-oidc-context'
import { CssBaseline, ThemeProvider } from '@mui/material'
import { oidcSettings } from '../config/oidc'
import { platformAdapter } from '../config/platform'
import { persistDesktopSession } from '../config/session'
import {
  createSystemBrowserSession,
  createUserManager,
  SessionProvider,
} from '../modules/identity'
import { theme } from '../styles/theme'

interface AppProvidersProps {
  children: ReactNode
}
const userManager = createUserManager(oidcSettings, platformAdapter, {
  persistSession: persistDesktopSession,
})
const systemBrowserSession = platformAdapter.systemBrowserAuth
  ? createSystemBrowserSession(
      userManager,
      platformAdapter.systemBrowserAuth,
      platformAdapter.openExternalLink,
    )
  : undefined

/** Removes the authorization code from the URL after the sign-in redirect. */
function onSigninCallback() {
  window.history.replaceState({}, document.title, window.location.pathname)
}
export default function AppProviders({ children }: AppProvidersProps) {
  return (
    <ThemeProvider theme={theme}>
      <CssBaseline />
      <AuthProvider userManager={userManager} onSigninCallback={onSigninCallback}>
      <SessionProvider systemBrowserSession={systemBrowserSession}>
        <BrowserRouter>{children}</BrowserRouter>
      </SessionProvider>
      </AuthProvider>
    </ThemeProvider>
  )
}
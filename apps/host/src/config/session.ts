/**
 * Desktop only: whether the session survives restarting the app. Defaults to
 * true; set VITE_DESKTOP_PERSIST_SESSION=false to sign out on every start.
 */
export const persistDesktopSession =
  (import.meta.env.VITE_DESKTOP_PERSIST_SESSION as string | undefined) !== 'false'

/**
 * Desktop only: whether the session survives restarting the app. Defaults to true; set
 * VITE_DESKTOP_PERSIST_SESSION=false to keep the session in the window only, so it ends when the
 * app closes.
 */
export const persistDesktopSession =
  (import.meta.env.VITE_DESKTOP_PERSIST_SESSION as string | undefined) !== 'false'

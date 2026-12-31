import * as Sentry from '@sentry/react'
import type { ErrorEvent } from '@sentry/react'
import type { RootOptions } from 'react-dom/client'

/**
 * Sentry collects every category by default, so each one is turned off: the app shows patient data
 * and the reports must never include it.
 */
const collectNothing = {
  userInfo: false,
  cookies: false,
  httpHeaders: false,
  httpBodies: [],
  urlQueryParams: false,
  graphQL: { document: false, variables: false },
  databaseQueryData: false,
  stackFrameVariables: false,
}

/**
 * Last check before sending: keeps the error types, their stack traces and the page path without the
 * query string. The error messages are removed because some could include patient data.
 */
export function removePersonalData(event: ErrorEvent): ErrorEvent {
  delete event.user
  delete event.extra
  delete event.breadcrumbs
  delete event.message
  event.exception?.values?.forEach((exception) => delete exception.value)
  event.request = event.request?.url ? { url: event.request.url.split(/[?#]/)[0] } : undefined
  return event
}

/**
 * Starts Sentry error tracking (DP-259) only when VITE_SENTRY_DSN is set. Errors only: no tracing,
 * session replay, session tracking or breadcrumbs.
 *
 * @returns the React root options that report rendering errors, or none when Sentry is off.
 */
export function initMonitoring(): RootOptions {
  const dsn = import.meta.env.VITE_SENTRY_DSN as string | undefined
  if (!dsn) return {}

  Sentry.init({
    dsn,
    environment: (import.meta.env.VITE_SENTRY_ENVIRONMENT as string | undefined) || 'local',
    dataCollection: collectNothing,
    maxBreadcrumbs: 0,
    integrations: (defaults) =>
      defaults.filter(({ name }) => name !== 'Breadcrumbs' && name !== 'BrowserSession'),
    beforeSend: removePersonalData,
  })

  // These options replace the React default, which prints the error, so it is printed here.
  const report = Sentry.reactErrorHandler((error) => console.error(error))
  return { onUncaughtError: report, onCaughtError: report, onRecoverableError: report }
}

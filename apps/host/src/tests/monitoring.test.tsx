import * as Sentry from '@sentry/react'
import { createRoot } from 'react-dom/client'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { initMonitoring, removePersonalData } from '../config/monitoring'

vi.mock('@sentry/react', async (importOriginal) => {
  const original = await importOriginal<typeof Sentry>()
  return { ...original, init: vi.fn(original.init) }
})

const DSN = 'http://public@localhost:1/1'

function BrokenPage(): never {
  throw new TypeError('Paciente Juan Pérez, cédula 1712345678')
}

describe('monitoring', () => {
  afterEach(async () => {
    await Sentry.close()
    vi.unstubAllEnvs()
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
    vi.mocked(Sentry.init).mockClear()
  })

  it('does not start Sentry without VITE_SENTRY_DSN', () => {
    vi.stubEnv('VITE_SENTRY_DSN', '')

    expect(initMonitoring()).toEqual({})
    expect(Sentry.init).not.toHaveBeenCalled()
  })

  it('reports a React rendering error once, with its type and stack trace but not its message', async () => {
    vi.stubEnv('VITE_SENTRY_DSN', DSN)
    vi.stubEnv('VITE_SENTRY_ENVIRONMENT', 'qa')
    vi.spyOn(console, 'error').mockImplementation(() => {})
    const send = vi.fn<typeof fetch>(() => Promise.resolve(new Response('{}')))
    vi.stubGlobal('fetch', send)

    const root = createRoot(document.createElement('div'), initMonitoring())
    root.render(<BrokenPage />)
    await vi.waitFor(() => expect(send).toHaveBeenCalled())
    await Sentry.flush(1000)

    expect(send).toHaveBeenCalledTimes(1)
    const body = String(send.mock.calls[0][1]?.body)
    expect(body).toContain('"type":"TypeError"')
    expect(body).toMatch(/"filename":"[^"]*monitoring\.test\.tsx/)
    expect(body).toMatch(/"lineno":\d+/)
    expect(body).not.toContain('Juan Pérez')
    expect(body).not.toContain('1712345678')
    expect(body).toContain('"environment":"qa"')
  })

  it('starts without tracing or session replay', () => {
    vi.stubEnv('VITE_SENTRY_DSN', DSN)
    initMonitoring()

    const options = Sentry.getClient()?.getOptions()
    expect(options?.tracesSampleRate).toBeUndefined()
    const names = options?.integrations.map(({ name }) => name)
    expect(names).toContain('GlobalHandlers')
    for (const name of ['BrowserTracing', 'Replay', 'Breadcrumbs', 'BrowserSession']) {
      expect(names).not.toContain(name)
    }
  })

  it('removes the data that could identify a patient', () => {
    const event = removePersonalData({
      type: undefined,
      user: { email: 'ana@example.com' },
      extra: { patient: 'Ana' },
      breadcrumbs: [{ message: 'Ana' }],
      message: 'Paciente Ana',
      request: {
        url: 'https://example.com/auth/callback?code=abc#top',
        headers: { Referer: 'https://example.com/?email=ana@example.com' },
      },
      exception: { values: [{ type: 'Error', value: 'render failed' }] },
    })

    expect(event).toEqual({
      type: undefined,
      request: { url: 'https://example.com/auth/callback' },
      exception: { values: [{ type: 'Error' }] },
    })
  })
})

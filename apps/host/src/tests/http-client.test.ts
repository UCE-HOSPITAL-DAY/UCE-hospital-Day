import axios, { AxiosError } from 'axios'
import type { AxiosAdapter, InternalAxiosRequestConfig } from 'axios'
import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  createApiClient,
  DEFAULT_REQUEST_TIMEOUT_MS,
  NetworkError,
  RequestTimeoutError,
  UnauthorizedError,
} from '@uce/shared'

const originalAdapter = axios.defaults.adapter

/** Clients created afterwards send their requests to this adapter instead of the network. */
function useAdapter(adapter: AxiosAdapter) {
  axios.defaults.adapter = adapter
}

function createClient(timeoutMs?: number) {
  return createApiClient({
    baseUrl: 'http://localhost:8080',
    getAccessToken: async () => 'token',
    timeoutMs,
  })
}

function failWith(code: string) {
  return vi.fn<AxiosAdapter>(async (config) => {
    throw new AxiosError('failed', code, config as InternalAxiosRequestConfig)
  })
}

afterEach(() => {
  axios.defaults.adapter = originalAdapter
})

describe('shared HTTP client', () => {
  it('waits 10 seconds by default', async () => {
    const adapter = vi.fn<AxiosAdapter>(async (config) => ({
      data: { status: 'UP' },
      status: 200,
      statusText: 'OK',
      headers: {},
      config,
    }))
    useAdapter(adapter)

    await expect(createClient().getHealth()).resolves.toEqual({ status: 'UP' })
    expect(DEFAULT_REQUEST_TIMEOUT_MS).toBe(10_000)
    expect(adapter.mock.calls[0][0].timeout).toBe(10_000)
  })

  it('reports a timeout with a readable message', async () => {
    const adapter = failWith(AxiosError.ETIMEDOUT)
    useAdapter(adapter)

    const request = createClient(2_000).getCurrentUser()

    await expect(request).rejects.toBeInstanceOf(RequestTimeoutError)
    await expect(request).rejects.toThrow('The server did not respond within 2 seconds')
    expect(adapter.mock.calls[0][0].timeout).toBe(2_000)
  })

  it('reports a network failure with a readable message', async () => {
    useAdapter(failWith(AxiosError.ERR_NETWORK))

    const request = createClient().getHealth()

    await expect(request).rejects.toBeInstanceOf(NetworkError)
    await expect(request).rejects.toThrow('Could not reach the server')
  })

  it('keeps reporting HTTP errors from the response', async () => {
    useAdapter(async (config) => {
      throw new AxiosError('Unauthorized', AxiosError.ERR_BAD_REQUEST, config, null, {
        data: null,
        status: 401,
        statusText: 'Unauthorized',
        headers: {},
        config,
      })
    })

    await expect(createClient().getCurrentUser()).rejects.toBeInstanceOf(UnauthorizedError)
  })

  it('leaves a cancelled request as it is', async () => {
    useAdapter(failWith(AxiosError.ERR_CANCELED))

    const request = createClient().getHealth()

    await expect(request).rejects.toBeInstanceOf(AxiosError)
    await expect(request).rejects.not.toBeInstanceOf(NetworkError)
  })
})

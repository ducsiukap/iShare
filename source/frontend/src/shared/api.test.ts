import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError, apiFetch, buildUrl, checkUpload, onGlobalError, rawRequest, TransportError } from './api'
import { authCoordinator } from './authCoordinator'
import type { AuthView } from './authTypes'

const auth: AuthView = {
  accessToken: 'one', accessExpiresAt: '2099-01-01T00:00:00Z', refreshToken: 'refresh-one', refreshExpiresAt: '2099-02-01T00:00:00Z',
  user: { id: 1, username: 'one', displayName: null, avatarUrl: null, role: 'USER' }, access: { destination: 'APP', policyVersionId: null },
}
const json = (status: number, data: unknown) => new Response(JSON.stringify({ code: status, message: 'message', data }), { status })
beforeEach(async () => {
  const epoch = authCoordinator.getSession().epoch
  if (epoch) await authCoordinator.clearIfEpoch(epoch)
  localStorage.clear()
  vi.stubGlobal('navigator', { ...navigator, locks: { request: (_name: string, run: () => Promise<unknown>) => run() } })
})
afterEach(() => { vi.restoreAllMocks(); vi.unstubAllGlobals() })

describe('API transport', () => {
  it('uses explicit backend origin and encoded query values', () => {
    expect(buildUrl('/feed', { tab: 'newest', cursor: null, q: '' })).toBe('http://localhost:8080/api/v1/feed?tab=newest')
    expect(buildUrl('/search', { tag: ['a', 'b'] })).toContain('tag=a&tag=b')
    expect(() => buildUrl('//evil.test')).toThrow()
  })
  it('unwraps numeric envelopes and preserves field errors and typed payload', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(json(400, { errors: [{ field: 'title', message: 'invalid' }], maxBytes: 5 }))
    const error = await apiFetch('/posts', { method: 'POST', body: {} }).catch((e: unknown) => e) as ApiError
    expect(error).toBeInstanceOf(ApiError)
    expect(error.status).toBe(400)
    expect(error.errors[0].field).toBe('title')
    expect(error.data).toMatchObject({ maxBytes: 5 })
    expect(error).not.toHaveProperty('code')
  })
  it('rejects string codes, status mismatch, absent data and non-object envelopes', async () => {
    const fetch = vi.spyOn(globalThis, 'fetch')
    for (const body of [{ code: 'TOKEN_EXPIRED' }, { code: 201, message: 'x', data: null }, { code: 200, message: 'x' }, null]) {
      fetch.mockResolvedValue(new Response(JSON.stringify(body), { status: 200 }))
      await expect(apiFetch('/feed')).rejects.toBeInstanceOf(TransportError)
    }
  })
  it('emits numeric global errors', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(json(429, { retryAfterSeconds: 30 }))
    const seen: ApiError[] = [], off = onGlobalError((e) => seen.push(e))
    await apiFetch('/search').catch(() => undefined)
    off()
    expect(seen[0].status).toBe(429)
    expect(seen[0].data).toEqual({ retryAfterSeconds: 30 })
  })
  it('refreshes once on protected 401 and retries with the new token', async () => {
    await authCoordinator.applyNewAuthIfGeneration(auth, authCoordinator.captureGeneration())
    const fetch = vi.spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(json(401, null))
      .mockResolvedValueOnce(json(200, { ...auth, accessToken: 'two', refreshToken: 'refresh-two' }))
      .mockResolvedValueOnce(json(200, { ok: true }))
    expect(await apiFetch('/me')).toEqual({ ok: true })
    expect(fetch).toHaveBeenCalledTimes(3)
    expect(fetch.mock.calls[1][0]).toBe('http://localhost:8080/api/v1/auth/refresh')
    expect(JSON.parse(fetch.mock.calls[1][1]!.body as string)).toEqual({ refreshToken: 'refresh-one' })
    expect((fetch.mock.calls[2][1]!.headers as Record<string, string>).Authorization).toBe('Bearer two')
    expect(fetch.mock.calls.every(([, init]) => init?.credentials === 'omit')).toBe(true)
  })
  it('never refreshes excluded auth commands or anonymous requests', async () => {
    await authCoordinator.applyNewAuthIfGeneration(auth, authCoordinator.captureGeneration())
    const fetch = vi.spyOn(globalThis, 'fetch').mockResolvedValue(json(401, null))
    for (const path of ['/auth/login', '/auth/logout', '/auth/refresh', '/auth/password/reset']) {
      await apiFetch(path, { method: 'POST' }).catch(() => undefined)
    }
    await apiFetch('/public', { auth: 'none' }).catch(() => undefined)
    expect(fetch).toHaveBeenCalledTimes(5)
  })
  it('preserves multipart and aborts; never retries network or 5xx', async () => {
    const fetch = vi.spyOn(globalThis, 'fetch').mockResolvedValue(json(200, null))
    const form = new FormData(), controller = new AbortController()
    await rawRequest('/upload', { method: 'POST', body: form, signal: controller.signal })
    expect(fetch.mock.calls[0][1]?.body).toBe(form)
    expect(fetch.mock.calls[0][1]?.headers).not.toHaveProperty('Content-Type')
    const abort = new DOMException('aborted', 'AbortError')
    fetch.mockRejectedValue(abort)
    await expect(apiFetch('/posts')).rejects.toBe(abort)
    fetch.mockResolvedValue(json(500, null))
    await expect(apiFetch('/posts', { method: 'POST' })).rejects.toMatchObject({ status: 500 })
    expect(fetch).toHaveBeenCalledTimes(3)
  })
  it('validates uploads locally', () => {
    expect(checkUpload(new File(['x'], 'a.gif', { type: 'image/gif' }), ['image'])).toBe('FILE_TYPE_NOT_ALLOWED')
    expect(checkUpload(new File(['x'], 'a.png', { type: 'image/png' }), ['image'])).toBeNull()
  })
  it('discards successful private responses after an account switch', async () => {
    await authCoordinator.applyNewAuthIfGeneration(auth, authCoordinator.captureGeneration())
    let finish!: (value: Response) => void
    vi.spyOn(globalThis, 'fetch').mockImplementation(() => new Promise((resolve) => { finish = resolve }))
    const pending = apiFetch('/me/private')
    await authCoordinator.applyNewAuthIfGeneration({ ...auth, user: { ...auth.user, id: 2 } }, authCoordinator.captureGeneration())
    finish(json(200, { secret: 'previous account' }))
    await expect(pending).rejects.toMatchObject({ kind: 'SESSION_SUPERSEDED' })
  })
  it('does not refresh twice when the retried request is also rejected', async () => {
    await authCoordinator.applyNewAuthIfGeneration(auth, authCoordinator.captureGeneration())
    const fetch = vi.spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(json(401, null))
      .mockResolvedValueOnce(json(200, { ...auth, accessToken: 'two', refreshToken: 'refresh-two' }))
      .mockResolvedValueOnce(json(401, null))
    await expect(apiFetch('/me')).rejects.toMatchObject({ status: 401 })
    expect(fetch).toHaveBeenCalledTimes(3)
    expect(authCoordinator.getSession().status).toBe('guest')
  })
  it('requires the exact success status for issuance and revocation commands', async () => {
    const fetch = vi.spyOn(globalThis, 'fetch').mockResolvedValue(json(201, null))
    await expect(rawRequest('/auth/logout', { method: 'POST', expectedStatus: 200 })).rejects.toMatchObject({ kind: 'INVALID_ENVELOPE' })
    fetch.mockResolvedValue(new Response(null, { status: 204 }))
    await expect(rawRequest('/auth/logout', { method: 'POST', expectedStatus: 200 })).rejects.toMatchObject({ kind: 'INVALID_ENVELOPE' })
  })
})

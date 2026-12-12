import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError, apiFetch, onGlobalError } from '@/shared/api'
import { authCoordinator } from '@/shared/authCoordinator'
import { isFeatureDisabled } from './api'

const json = (status: number, data: unknown) => new Response(JSON.stringify({ code: status, message: 'message', data }), { status })

beforeEach(async () => {
  const epoch = authCoordinator.getSession().epoch
  if (epoch) await authCoordinator.clearIfEpoch(epoch)
  localStorage.clear()
})
afterEach(() => { vi.restoreAllMocks() })

describe('isFeatureDisabled', () => {
  it('recognises only a 403 that carries the featureDisabled flag', () => {
    expect(isFeatureDisabled(new ApiError(403, 'x', { featureDisabled: true }))).toBe(true)
    expect(isFeatureDisabled(new ApiError(403, 'x', null))).toBe(false)
    expect(isFeatureDisabled(new ApiError(403, 'x', { featureDisabled: false }))).toBe(false)
    expect(isFeatureDisabled(new ApiError(429, 'x', { featureDisabled: true }))).toBe(false)
    expect(isFeatureDisabled(new Error('x'))).toBe(false)
  })
})

describe('apiFetch handles', () => {
  it('lets a screen keep an error away from the app-wide handlers, and only that error', async () => {
    const listener = vi.fn()
    const off = onGlobalError(listener)
    const fetch = vi.spyOn(globalThis, 'fetch').mockImplementation(async () => json(429, { retryAfterSeconds: 12 }))
    const handles = (e: ApiError) => e.status === 429

    await expect(apiFetch('/conversations/1/messages', { method: 'POST', body: {}, handles })).rejects.toBeInstanceOf(ApiError)
    expect(listener).not.toHaveBeenCalled()

    await expect(apiFetch('/conversations/1/messages', { method: 'POST', body: {} })).rejects.toBeInstanceOf(ApiError)
    expect(listener).toHaveBeenCalledTimes(1)

    fetch.mockImplementation(async () => json(403, { access: { destination: 'BANNED' } }))
    await expect(apiFetch('/conversations', { handles })).rejects.toBeInstanceOf(ApiError)
    expect(listener).toHaveBeenCalledTimes(2)
    off()
  })
})

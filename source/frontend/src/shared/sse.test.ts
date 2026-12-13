import { describe, expect, it, vi } from 'vitest'
import { isValidSsePayload, parseSseChunk, readAuthenticatedStream } from './sse'

vi.mock('./authCoordinator', () => ({
  authCoordinator: {
    getSession: () => ({ epoch: 'epoch-1' }),
    registerCleanup: () => () => {},
  },
}))

describe('sse transport helpers', () => {
  it('parses SSE frames, ignores ping comments, and bounds oversized buffers', () => {
    const seen: Array<{ event: string; data: string }> = []
    const rest1 = parseSseChunk(': ping\r\n\r\nevent: notification.chat\r\ndata: {"unreadConversations":2}\r\n\r\nevent: notification', (event, data) => {
      seen.push({ event, data })
    })
    expect(seen).toEqual([{ event: 'notification.chat', data: '{"unreadConversations":2}' }])
    expect(rest1).toBe('event: notification')

    const oversized = 'x'.repeat(200_000)
    const rest2 = parseSseChunk(oversized, () => {})
    expect(rest2.length).toBeLessThanOrEqual(128 * 1024)
  })

  it('validates structured event payloads', () => {
    expect(isValidSsePayload('notification.chat', { unreadConversations: 1 })).toBe(true)
    expect(isValidSsePayload('notification.chat', 'not-an-object')).toBe(false)
    expect(isValidSsePayload('notification.created', null)).toBe(false)
    expect(isValidSsePayload('notification.created', { notificationId: 5 })).toBe(true)
    expect(isValidSsePayload('banner.changed', 'plain')).toBe(true)
  })

  it('returns forbidden on 403, unauthorized on 401, and parses Retry-After on 429', async () => {
    const fetchMock = vi.fn()
    vi.stubGlobal('fetch', fetchMock)

    fetchMock.mockResolvedValueOnce(new Response(null, { status: 403 }))
    await expect(
      readAuthenticatedStream(() => {}, new AbortController().signal, () => {}, 'epoch-1', 'tok'),
    ).resolves.toBe('forbidden')

    fetchMock.mockResolvedValueOnce(new Response(null, { status: 401 }))
    await expect(
      readAuthenticatedStream(() => {}, new AbortController().signal, () => {}, 'epoch-1', 'tok'),
    ).resolves.toBe('unauthorized')

    fetchMock.mockResolvedValueOnce(new Response(null, { status: 429, headers: { 'Retry-After': '7' } }))
    await expect(
      readAuthenticatedStream(() => {}, new AbortController().signal, () => {}, 'epoch-1', 'tok'),
    ).resolves.toEqual({ retryAfterMs: 7000 })

    vi.unstubAllGlobals()
  })
})

import { afterEach, describe, expect, it, vi } from 'vitest'
import { parseSseChunk, readAuthenticatedStream } from './sse'
import { authCoordinator } from './authCoordinator'

describe('parseSseChunk', () => {
  it('tách sự kiện hoàn chỉnh, bỏ ping, giữ phần dở', () => {
    const events: Array<[string, string]> = []
    const rest = parseSseChunk(': ping\n\nevent: chat.message\ndata: {"id":1}\n\nevent: banner.changed\ndata: nu', (e, d) => events.push([e, d]))
    expect(events).toEqual([['chat.message', '{"id":1}']])
    expect(rest).toBe('event: banner.changed\ndata: nu')
  })
})

afterEach(() => vi.restoreAllMocks())
it('uses the API origin with Bearer and ignores buffered events from an obsolete epoch', async () => {
  const emit = vi.fn(), controller = new AbortController()
  const fetch = vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response('event: session.revoked\ndata: {}\n\n', { status: 200 }))
  vi.spyOn(authCoordinator, 'getSession').mockReturnValue({ status: 'ready', epoch: 'new', user: null, access: null, maintenance: false })
  await readAuthenticatedStream(emit, controller.signal, () => undefined, 'old', 'old-token')
  expect(fetch.mock.calls[0][0]).toBe('http://localhost:8080/api/v1/stream')
  expect(fetch.mock.calls[0][1]).toMatchObject({ credentials: 'omit', headers: { Authorization: 'Bearer old-token' } })
  expect(emit).not.toHaveBeenCalled()
})

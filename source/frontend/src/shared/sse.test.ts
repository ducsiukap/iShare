import { describe, expect, it } from 'vitest'
import { parseSseChunk } from './sse'

describe('parseSseChunk', () => {
  it('tách sự kiện hoàn chỉnh, bỏ ping, giữ phần dở', () => {
    const events: Array<[string, string]> = []
    const rest = parseSseChunk(': ping\n\nevent: chat.message\ndata: {"id":1}\n\nevent: banner.changed\ndata: nu', (e, d) => events.push([e, d]))
    expect(events).toEqual([['chat.message', '{"id":1}']])
    expect(rest).toBe('event: banner.changed\ndata: nu')
  })
})

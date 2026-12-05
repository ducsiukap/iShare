import { createContext, createElement, useContext, useEffect, useEffectEvent, useState, type ReactNode } from 'react'
import { getToken, refreshOnce, useSession } from './auth'

/**
 * Luồng SSE `GET /api/v1/stream` (ARCH-001 §6.9): một luồng mỗi tab sau khi đăng nhập, đọc bằng `fetch` để gửi được
 * header Authorization (không dùng `EventSource`). Mất kết nối → nối lại lùi dần 1s, 2s, 4s… tối đa 30s; nối lại
 * xong gọi `onReconnect` để làm mới dữ liệu đang xem (DB là nguồn sự thật — DEC-069).
 */

export type SseEventName =
  | 'notification.created'
  | 'notification.unread-count'
  | 'notification.chat'
  | 'chat.message'
  | 'chat.recalled'
  | 'chat.read'
  | 'banner.changed'
  | 'session.revoked'

type Handler = (data: unknown) => void

class SseBus {
  private handlers = new Map<string, Set<Handler>>()

  on(name: string, handler: Handler): () => void {
    let set = this.handlers.get(name)
    if (!set) this.handlers.set(name, (set = new Set()))
    set.add(handler)
    return () => set.delete(handler)
  }

  emit(name: string, data: unknown) {
    for (const handler of this.handlers.get(name) ?? []) handler(data)
  }
}

const SseContext = createContext<SseBus | null>(null)

/** Tách các sự kiện hoàn chỉnh khỏi phần đệm; trả phần còn dở. */
export function parseSseChunk(buffer: string, dispatch: (event: string, data: string) => void): string {
  const blocks = buffer.replace(/\r\n/g, '\n').split('\n\n')
  const rest = blocks.pop() ?? ''
  for (const block of blocks) {
    let event = 'message'
    const data: string[] = []
    for (const line of block.split('\n')) {
      if (line.startsWith(':')) continue // ": ping" giữ kết nối
      const i = line.indexOf(':')
      const field = i < 0 ? line : line.slice(0, i)
      const value = i < 0 ? '' : line.slice(i + 1).replace(/^ /, '')
      if (field === 'event') event = value
      else if (field === 'data') data.push(value)
    }
    if (data.length) dispatch(event, data.join('\n'))
  }
  return rest
}

const MAX_BACKOFF_MS = 30_000

async function readStream(bus: SseBus, signal: AbortSignal, onOpen: () => void): Promise<'closed' | 'unauthorized'> {
  const res = await fetch('/api/v1/stream', {
    headers: { Accept: 'text/event-stream', Authorization: `Bearer ${getToken() ?? ''}` },
    credentials: 'same-origin',
    cache: 'no-store',
    signal,
  })
  if (res.status === 401) return 'unauthorized'
  if (!res.ok || !res.body) throw new Error(`SSE ${res.status}`)
  onOpen()
  const reader = res.body.pipeThrough(new TextDecoderStream()).getReader()
  let buffer = ''
  for (;;) {
    const { value, done } = await reader.read()
    if (done) return 'closed'
    buffer = parseSseChunk(buffer + value, (event, raw) => {
      let data: unknown = raw
      try {
        data = JSON.parse(raw)
      } catch {
        // dữ liệu không phải JSON: chuyển nguyên chuỗi
      }
      bus.emit(event, data)
    })
  }
}

export interface SseProviderProps {
  /** Gọi sau mỗi lần nối lại thành công (không gọi ở lần mở đầu tiên). */
  onReconnect?: () => void
  children: ReactNode
}

/** Bọc app: mở luồng khi đã đăng nhập, đóng khi đăng xuất. */
export function SseProvider({ onReconnect, children }: SseProviderProps) {
  const [bus] = useState(() => new SseBus())
  const { status, user } = useSession()
  const reconnected = useEffectEvent(() => onReconnect?.())

  useEffect(() => {
    if (status !== 'authenticated') return
    const controller = new AbortController()
    let attempt = 0
    let opened = false
    ;(async () => {
      while (!controller.signal.aborted) {
        try {
          const result = await readStream(bus, controller.signal, () => {
            if (opened) reconnected()
            opened = true
            attempt = 0
          })
          if (result === 'unauthorized' && !(await refreshOnce())) return
        } catch {
          if (controller.signal.aborted) return
        }
        const delay = Math.min(MAX_BACKOFF_MS, 1000 * 2 ** attempt)
        attempt += 1
        await new Promise((resolve) => setTimeout(resolve, delay))
      }
    })()
    return () => controller.abort()
  }, [bus, status, user?.id])

  return createElement(SseContext.Provider, { value: bus }, children)
}

/** Nghe một loại sự kiện SSE trong khi component còn gắn. */
export function useSseEvent<T>(name: SseEventName, handler: (data: T) => void) {
  const bus = useContext(SseContext)
  const onEvent = useEffectEvent((data: unknown) => handler(data as T))
  useEffect(() => {
    if (!bus) return
    return bus.on(name, (data) => onEvent(data))
  }, [bus, name])
}

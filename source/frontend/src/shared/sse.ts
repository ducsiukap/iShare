import { createContext, createElement, useContext, useEffect, useEffectEvent, useState, type ReactNode } from 'react'
import { getToken, refreshOnce, useSession } from './auth'
import { authCoordinator } from './authCoordinator'
import { API_BASE } from './apiOrigin'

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

const MAX_BUFFER_CHARS = 128 * 1024
const MAX_BACKOFF_MS = 30_000
const MAX_RETRY_AFTER_MS = 60_000

const STRUCTURED_EVENTS = new Set<string>([
  'notification.created',
  'notification.unread-count',
  'notification.chat',
  'chat.message',
  'chat.recalled',
  'chat.read',
])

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

function isPlainObject(value: unknown): value is Record<string, unknown> {
  return value !== null && typeof value === 'object' && !Array.isArray(value)
}

export function isValidSsePayload(event: string, data: unknown): boolean {
  if (!STRUCTURED_EVENTS.has(event)) return true
  return isPlainObject(data)
}

/** Tách các sự kiện hoàn chỉnh khỏi phần đệm; trả phần còn dở (có giới hạn bộ đệm). */
export function parseSseChunk(buffer: string, dispatch: (event: string, data: string) => void): string {
  const normalized = buffer.replace(/\r\n/g, '\n')
  const bounded =
    normalized.length > MAX_BUFFER_CHARS
      ? normalized.slice(normalized.length - MAX_BUFFER_CHARS)
      : normalized
  const blocks = bounded.split('\n\n')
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
  return rest.length > MAX_BUFFER_CHARS ? '' : rest
}

export type StreamOutcome =
  | 'closed'
  | 'unauthorized'
  | 'forbidden'
  | { retryAfterMs: number }

function parseRetryAfterMs(headerValue: string | null): number | null {
  if (!headerValue) return null
  const seconds = Number(headerValue.trim())
  if (!Number.isFinite(seconds) || seconds <= 0) return null
  return Math.min(MAX_RETRY_AFTER_MS, Math.max(1000, Math.round(seconds * 1000)))
}

export async function readAuthenticatedStream(
  dispatch: (event: string, data: unknown) => void,
  signal: AbortSignal,
  onOpen: () => void,
  epoch: string,
  token: string,
): Promise<StreamOutcome> {
  const res = await fetch(`${API_BASE}/stream`, {
    headers: { Accept: 'text/event-stream', Authorization: `Bearer ${token}` },
    credentials: 'omit',
    redirect: 'error',
    cache: 'no-store',
    signal,
  })
  if (signal.aborted || authCoordinator.getSession().epoch !== epoch) return 'closed'
  if (res.status === 401) return 'unauthorized'
  if (res.status === 403) return 'forbidden'
  if (res.status === 429 || res.status === 503) {
    const retryAfterMs = parseRetryAfterMs(res.headers.get('Retry-After'))
    if (retryAfterMs !== null) return { retryAfterMs }
    throw new Error(`SSE ${res.status}`)
  }
  if (!res.ok || !res.body) throw new Error(`SSE ${res.status}`)
  onOpen()
  const reader = res.body.pipeThrough(new TextDecoderStream()).getReader()
  let buffer = ''
  for (;;) {
    const { value, done } = await reader.read()
    if (done || signal.aborted || authCoordinator.getSession().epoch !== epoch) return 'closed'
    buffer = parseSseChunk(buffer + value, (event, raw) => {
      let data: unknown = raw
      try {
        data = JSON.parse(raw)
      } catch {
        // dữ liệu không phải JSON: giữ nguyên chuỗi để kiểm tra schema bên dưới
      }
      if (!isValidSsePayload(event, data)) return
      if (!signal.aborted && authCoordinator.getSession().epoch === epoch) dispatch(event, data)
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
  const { status, epoch, access } = useSession()
  const token = getToken()
  const reconnected = useEffectEvent(() => onReconnect?.())

  useEffect(() => {
    if (status !== 'ready' || access?.destination !== 'APP' || !epoch || !token) return
    const controller = new AbortController()
    const stop = authCoordinator.registerCleanup((oldEpoch) => { if (oldEpoch === epoch) controller.abort() })
    let attempt = 0
    let opened = false
    ;(async () => {
      while (!controller.signal.aborted) {
        let forcedDelayMs: number | null = null
        try {
          const result = await readAuthenticatedStream((name, data) => bus.emit(name, data), controller.signal, () => {
            if (opened) reconnected()
            opened = true
            attempt = 0
          }, epoch, token)
          if (controller.signal.aborted || authCoordinator.getSession().epoch !== epoch) return
          if (result === 'forbidden') return
          if (result === 'unauthorized' && !(await refreshOnce())) return
          if (typeof result === 'object' && 'retryAfterMs' in result) {
            forcedDelayMs = result.retryAfterMs
          }
        } catch {
          if (controller.signal.aborted) return
        }
        const delay = forcedDelayMs ?? Math.min(MAX_BACKOFF_MS, 1000 * 2 ** attempt)
        attempt += 1
        await new Promise<void>((resolve) => {
          if (controller.signal.aborted) return resolve()
          const finished = () => { clearTimeout(timer); controller.signal.removeEventListener('abort', finished); resolve() }
          const timer = setTimeout(finished, delay)
          controller.signal.addEventListener('abort', finished, { once: true })
        })
      }
    })()
    return () => { stop(); controller.abort() }
  }, [bus, status, epoch, token, access?.destination])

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

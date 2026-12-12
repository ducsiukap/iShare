import type { InfiniteData } from '@tanstack/react-query'
import type { CursorPage } from '@/shared/api'
import { dayKey } from '@/shared/format'
import type { ChatReadEvent, ConversationSummary, MessageView, ReaderView } from './types'

/** BR-M16-08: một tin dài 1–1.000 từ. */
export const MAX_WORDS = 1000
/** Hết hạn mức 30 tin / 60 giây: thời gian khóa nút gửi khi server không nói rõ. */
export const DEFAULT_RETRY_SECONDS = 10

/** Từ là một cụm ký tự không phải khoảng trắng — cùng cách đếm với backend (`Message.countWords`). */
export function countWords(text: string): number {
  const trimmed = text.trim()
  return trimmed ? trimmed.split(/\s+/u).length : 0
}

export type DraftProblem = 'empty' | 'long'

/** Kiểm trước khi gửi (FR-M16-05.11, .12); backend vẫn kiểm lại. */
export function draftProblem(text: string): DraftProblem | null {
  if (!text.trim()) return 'empty'
  return countWords(text) > MAX_WORDS ? 'long' : null
}

export type MessagePages = InfiniteData<CursorPage<MessageView>, string | undefined>
export type InboxPages = InfiniteData<CursorPage<ConversationSummary>, string | undefined>

/** Các trang (mới → cũ) thành một danh sách cũ → mới, bỏ tin trùng id. */
export function listMessages(pages: ReadonlyArray<CursorPage<MessageView>> | undefined): MessageView[] {
  const seen = new Set<number>()
  const out: MessageView[] = []
  for (const page of [...(pages ?? [])].reverse()) {
    for (const message of [...page.items].reverse()) {
      if (seen.has(message.id)) continue
      seen.add(message.id)
      out.push(message)
    }
  }
  return out
}

/** Chỉ tin mới nhất mang trạng thái đọc (FR-M16-07.08). */
function keepReceiptOnNewest(pages: ReadonlyArray<CursorPage<MessageView>>): CursorPage<MessageView>[] {
  const newest = Math.max(0, ...pages.flatMap((page) => page.items.map((m) => m.id)))
  return pages.map((page) => ({
    ...page,
    items: page.items.map((m) => (m.id !== newest && m.receipt ? { ...m, receipt: null } : m)),
  }))
}

/**
 * Thêm tin vừa gửi hoặc vừa nhận vào cache trang. Cùng id thì thay tại chỗ nhưng không hạ "Đã xem" về "Đã gửi"
 * khi phản hồi POST đến muộn hơn sự kiện đọc. Chưa tải trang nào thì không làm gì (sẽ tải từ server).
 */
export function upsertMessage(data: MessagePages | undefined, message: MessageView): MessagePages | undefined {
  if (!data || data.pages.length === 0) return data
  const exists = data.pages.some((page) => page.items.some((m) => m.id === message.id))
  let pages: CursorPage<MessageView>[]
  if (exists) {
    pages = data.pages.map((page) => ({
      ...page,
      items: page.items.map((m) => {
        if (m.id !== message.id) return m
        const keep = m.receipt?.status === 'SEEN' && message.receipt?.status !== 'SEEN'
        return { ...message, receipt: keep ? m.receipt : message.receipt }
      }),
    }))
  } else {
    const [first, ...rest] = data.pages
    const items = [...first.items, message].sort((a, b) => b.id - a.id)
    pages = [{ ...first, items }, ...rest]
  }
  return { ...data, pages: keepReceiptOnNewest(pages) }
}

export interface ReadContext {
  viewerId: number
  /** Tên và ảnh của người đọc nếu đã biết (người kia của cuộc 1-1, người gửi trước đó). */
  person: (userId: number) => ReaderView | null
}

/**
 * Áp sự kiện `chat.read` của người khác vào tin mới nhất: thêm người đọc, "Đã gửi" → "Đã xem". `refetch` là true khi
 * chưa biết người đọc là ai nên phải tải lại từ server.
 */
export function applyRead(data: MessagePages | undefined, event: ChatReadEvent, ctx: ReadContext): { data: MessagePages | undefined; refetch: boolean } {
  if (!data) return { data, refetch: false }
  const all = data.pages.flatMap((page) => page.items)
  const newest = all.reduce<MessageView | null>((best, m) => (best === null || m.id > best.id ? m : best), null)
  if (!newest || event.lastReadMessageId < newest.id || event.userId === newest.senderId) return { data, refetch: false }
  const readers = newest.receipt?.readers ?? []
  // Người xem tự đọc ở tab khác: trạng thái là "Đã xem" nhưng không hiện avatar của chính mình.
  if (event.userId === ctx.viewerId) {
    if (newest.receipt?.status === 'SEEN') return { data, refetch: false }
    return { data: withReceipt(data, newest.id, { status: 'SEEN', readers }), refetch: false }
  }
  if (readers.some((r) => r.userId === event.userId)) return { data, refetch: false }
  const person = ctx.person(event.userId)
  if (!person) return { data, refetch: true }
  return { data: withReceipt(data, newest.id, { status: 'SEEN', readers: [...readers, person] }), refetch: false }
}

function withReceipt(data: MessagePages, id: number, receipt: NonNullable<MessageView['receipt']>): MessagePages {
  return { ...data, pages: data.pages.map((page) => ({ ...page, items: page.items.map((m) => (m.id === id ? { ...m, receipt } : m)) })) }
}

export interface IncomingContext {
  viewerId: number
  /** Cuộc đang mở: tin mới của nó không đánh dấu chưa đọc. */
  activeId: number | null
}

/** Đưa cuộc có tin mới lên đầu hộp thư. `missing` là true khi cuộc chưa có trong cache (cuộc mới) → tải lại hộp thư. */
export function applyIncoming(data: InboxPages | undefined, message: MessageView, ctx: IncomingContext): { data: InboxPages | undefined; missing: boolean } {
  if (!data) return { data, missing: false }
  let found: ConversationSummary | null = null
  for (const page of data.pages) for (const item of page.items) if (item.id === message.conversationId) found = item
  if (!found) return { data, missing: true }
  const mine = message.senderId === ctx.viewerId
  const updated: ConversationSummary = {
    ...found,
    lastMessage: message.recalled ? null : message.content,
    lastMessageRecalled: message.recalled,
    lastMessageMine: mine,
    lastMessageAt: message.sentAt,
    unread: !mine && message.conversationId !== ctx.activeId,
  }
  const pages = data.pages.map((page, index) => {
    const items = page.items.filter((item) => item.id !== message.conversationId)
    return index === 0 ? { ...page, items: [updated, ...items] } : { ...page, items }
  })
  return { data: { ...data, pages }, missing: false }
}

/** Bỏ dấu chưa đọc của một cuộc (sau khi đã ghi mốc đọc). */
export function markConversationRead(data: InboxPages | undefined, id: number): InboxPages | undefined {
  if (!data) return data
  return { ...data, pages: data.pages.map((page) => ({ ...page, items: page.items.map((c) => (c.id === id && c.unread ? { ...c, unread: false } : c)) })) }
}

export type TimelineEntry =
  | { kind: 'date'; key: string; iso: string }
  | { kind: 'message'; key: string; message: MessageView; mine: boolean; showSender: boolean }

/** Xen ngăn ngày vào danh sách tin; nhóm chat hiện tên người gửi ở tin đầu của mỗi chuỗi cùng người. */
export function buildTimeline(messages: MessageView[], viewerId: number, isGroup: boolean): TimelineEntry[] {
  const out: TimelineEntry[] = []
  let day = ''
  let previous: MessageView | null = null
  for (const message of messages) {
    const key = dayKey(message.sentAt)
    if (key !== day) {
      out.push({ kind: 'date', key: `d-${key}`, iso: message.sentAt })
      day = key
      previous = null
    }
    const mine = message.senderId === viewerId
    out.push({ kind: 'message', key: `m-${message.id}`, message, mine, showSender: isGroup && !mine && previous?.senderId !== message.senderId })
    previous = message
  }
  return out
}

/** Tin mới nhất của cuộc (bất kể người gửi). */
export function newestMessage(messages: MessageView[]): MessageView | null {
  return messages.length ? messages[messages.length - 1] : null
}

/** Tên gọi ở câu chào ("Bắt đầu trò chuyện với Lan"): từ cuối của tên người Việt; tên đã che giữ nguyên. */
export function givenName(displayName: string, masked: boolean): string {
  if (masked) return displayName
  const words = displayName.trim().split(/\s+/u)
  return words[words.length - 1] ?? displayName
}

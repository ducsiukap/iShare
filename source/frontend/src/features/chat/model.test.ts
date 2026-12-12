import { describe, expect, it } from 'vitest'
import type { CursorPage } from '@/shared/api'
import {
  applyIncoming,
  applyRead,
  buildTimeline,
  countWords,
  draftProblem,
  givenName,
  listMessages,
  markConversationRead,
  newestMessage,
  upsertMessage,
  type InboxPages,
  type MessagePages,
} from './model'
import type { ConversationSummary, MessageView, ReaderView, ReceiptView } from './types'

const message = (id: number, over: Partial<MessageView> = {}): MessageView => ({
  id, conversationId: 7, senderId: 2, senderDisplayName: 'An', senderAvatarUrl: null, senderState: 'active',
  content: `tin ${id}`, sentAt: `2026-12-06T03:${String(id % 60).padStart(2, '0')}:00Z`, recalled: false, receipt: null, ...over,
})
const pagesOf = (...pages: MessageView[][]): MessagePages => ({
  pages: pages.map((items, i) => ({ items, nextCursor: i < pages.length - 1 ? 'next' : null }) as CursorPage<MessageView>),
  pageParams: pages.map(() => undefined),
})
const ids = (data: MessagePages | undefined) => data!.pages.flatMap((p) => p.items.map((m) => m.id))
const sent: ReceiptView = { status: 'SENT', readers: [] }
const reader = (userId: number): ReaderView => ({ userId, displayName: `Người ${userId}`, avatarUrl: null })

describe('draft rules (FR-M16-05.11/.12)', () => {
  it('counts words as runs of non-whitespace', () => {
    expect(countWords('')).toBe(0)
    expect(countWords('  \n\t ')).toBe(0)
    expect(countWords('một')).toBe(1)
    expect(countWords('  Mai  ôn\tthi\nnhé 😀 ')).toBe(5)
  })
  it('rejects empty and over-long drafts, accepts the 1,000th word', () => {
    expect(draftProblem('')).toBe('empty')
    expect(draftProblem('   \n')).toBe('empty')
    expect(draftProblem('từ '.repeat(1000))).toBeNull()
    expect(draftProblem('từ '.repeat(1001))).toBe('long')
    expect(draftProblem('xin chào')).toBeNull()
  })
})

describe('listMessages', () => {
  it('turns newest-first pages into oldest-to-newest, without duplicates', () => {
    const data = pagesOf([message(5), message(4), message(3)], [message(3), message(2), message(1)])
    expect(listMessages(data.pages).map((m) => m.id)).toEqual([1, 2, 3, 4, 5])
  })
  it('handles no pages', () => {
    expect(listMessages(undefined)).toEqual([])
    expect(newestMessage([])).toBeNull()
    expect(newestMessage(listMessages(pagesOf([message(2), message(1)]).pages))?.id).toBe(2)
  })
})

describe('upsertMessage', () => {
  it('does nothing before the first page is loaded', () => {
    expect(upsertMessage(undefined, message(1))).toBeUndefined()
  })
  it('puts a new message first and moves the receipt to it', () => {
    const data = pagesOf([message(2, { receipt: { status: 'SEEN', readers: [reader(3)] } }), message(1)])
    const next = upsertMessage(data, message(3, { receipt: sent }))!
    expect(ids(next)).toEqual([3, 2, 1])
    expect(next.pages[0].items[0].receipt).toEqual(sent)
    expect(next.pages[0].items[1].receipt).toBeNull()
  })
  it('replaces the same message instead of duplicating it (SSE and POST both arrive)', () => {
    const data = pagesOf([message(2, { receipt: sent }), message(1)])
    const next = upsertMessage(data, message(2, { content: 'đã sửa', receipt: sent }))!
    expect(ids(next)).toEqual([2, 1])
    expect(next.pages[0].items[0].content).toBe('đã sửa')
  })
  it('never downgrades Đã xem to Đã gửi when the POST answer arrives late', () => {
    const seen: ReceiptView = { status: 'SEEN', readers: [reader(3)] }
    const data = pagesOf([message(2, { receipt: seen })])
    const next = upsertMessage(data, message(2, { receipt: sent }))!
    expect(next.pages[0].items[0].receipt).toEqual(seen)
  })
  it('leaves older pages alone', () => {
    const data = pagesOf([message(4)], [message(2), message(1)])
    const next = upsertMessage(data, message(5))!
    expect(next.pages[1].items.map((m) => m.id)).toEqual([2, 1])
  })
})

describe('applyRead (chat.read of another member)', () => {
  const ctx = { viewerId: 1, person: (id: number) => (id === 3 ? reader(3) : null) }
  const data = () => pagesOf([message(9, { senderId: 1, receipt: sent }), message(8, { senderId: 1 })])

  it('adds the reader to the newest message and flips Đã gửi to Đã xem', () => {
    const { data: next, refetch } = applyRead(data(), { conversationId: 7, userId: 3, lastReadMessageId: 9 }, ctx)
    expect(refetch).toBe(false)
    expect(next!.pages[0].items[0].receipt).toEqual({ status: 'SEEN', readers: [reader(3)] })
  })
  it('ignores a reader who has not reached the newest message', () => {
    const before = data()
    expect(applyRead(before, { conversationId: 7, userId: 3, lastReadMessageId: 8 }, ctx).data).toBe(before)
  })
  it('ignores the sender and a reader already listed', () => {
    const before = pagesOf([message(9, { senderId: 3 })])
    expect(applyRead(before, { conversationId: 7, userId: 3, lastReadMessageId: 9 }, ctx).data).toBe(before)
    const listed = pagesOf([message(9, { senderId: 1, receipt: { status: 'SEEN', readers: [reader(3)] } })])
    expect(applyRead(listed, { conversationId: 7, userId: 3, lastReadMessageId: 9 }, ctx).data).toBe(listed)
  })
  it('asks for a reload when the reader is unknown', () => {
    expect(applyRead(data(), { conversationId: 7, userId: 99, lastReadMessageId: 9 }, ctx).refetch).toBe(true)
  })
  it('marks the viewer’s own read from another tab as seen without listing the viewer', () => {
    const { data: next } = applyRead(pagesOf([message(9, { senderId: 2, receipt: sent })]), { conversationId: 7, userId: 1, lastReadMessageId: 9 }, ctx)
    expect(next!.pages[0].items[0].receipt).toEqual({ status: 'SEEN', readers: [] })
  })
  it('does nothing without loaded pages', () => {
    expect(applyRead(undefined, { conversationId: 7, userId: 3, lastReadMessageId: 9 }, ctx)).toEqual({ data: undefined, refetch: false })
  })
})

describe('inbox updates', () => {
  const summary = (id: number, over: Partial<ConversationSummary> = {}): ConversationSummary => ({
    id, type: 'DIRECT', name: `Người ${id}`, avatarUrl: null, lastMessage: 'cũ', lastMessageRecalled: false, lastMessageMine: false,
    lastMessageAt: '2026-12-01T00:00:00Z', unread: false, muted: false, ...over,
  })
  const inbox = (...pages: ConversationSummary[][]): InboxPages => ({
    pages: pages.map((items) => ({ items, nextCursor: null })), pageParams: pages.map(() => undefined),
  })

  it('moves the conversation to the top and marks it unread when someone else wrote', () => {
    const { data, missing } = applyIncoming(inbox([summary(1), summary(2)], [summary(3)]), message(50, { conversationId: 3, senderId: 9, content: 'mới' }), { viewerId: 1, activeId: null })
    expect(missing).toBe(false)
    expect(data!.pages[0].items.map((c) => c.id)).toEqual([3, 1, 2])
    expect(data!.pages[1].items).toEqual([])
    expect(data!.pages[0].items[0]).toMatchObject({ lastMessage: 'mới', unread: true, lastMessageMine: false })
  })
  it('does not flag my own message or the open conversation as unread', () => {
    const mine = applyIncoming(inbox([summary(1)]), message(5, { conversationId: 1, senderId: 1 }), { viewerId: 1, activeId: null })
    expect(mine.data!.pages[0].items[0]).toMatchObject({ unread: false, lastMessageMine: true })
    const open = applyIncoming(inbox([summary(1)]), message(5, { conversationId: 1, senderId: 9 }), { viewerId: 1, activeId: 1 })
    expect(open.data!.pages[0].items[0].unread).toBe(false)
  })
  it('shows a recalled message without text', () => {
    const { data } = applyIncoming(inbox([summary(1)]), message(5, { conversationId: 1, senderId: 9, content: null, recalled: true }), { viewerId: 1, activeId: null })
    expect(data!.pages[0].items[0]).toMatchObject({ lastMessage: null, lastMessageRecalled: true })
  })
  it('reports a conversation that is not in the cache yet', () => {
    expect(applyIncoming(inbox([summary(1)]), message(5, { conversationId: 77 }), { viewerId: 1, activeId: null }).missing).toBe(true)
    expect(applyIncoming(undefined, message(5), { viewerId: 1, activeId: null })).toEqual({ data: undefined, missing: false })
  })
  it('clears only the unread dot of the chosen conversation', () => {
    const next = markConversationRead(inbox([summary(1, { unread: true }), summary(2, { unread: true })]), 1)!
    expect(next.pages[0].items.map((c) => c.unread)).toEqual([false, true])
    expect(markConversationRead(undefined, 1)).toBeUndefined()
  })
})

describe('buildTimeline', () => {
  it('inserts a date separator per day and names group senders once per run', () => {
    const day1 = (id: number, senderId: number) => message(id, { senderId, sentAt: '2026-12-05T03:00:00Z' })
    const day2 = (id: number, senderId: number) => message(id, { senderId, sentAt: '2026-12-06T03:00:00Z' })
    const timeline = buildTimeline([day1(1, 2), day1(2, 2), day1(3, 1), day2(4, 2)], 1, true)
    expect(timeline.map((e) => (e.kind === 'date' ? 'date' : `m${e.message.id}${e.showSender ? '*' : ''}${e.mine ? '!' : ''}`))).toEqual([
      'date', 'm1*', 'm2', 'm3!', 'date', 'm4*',
    ])
  })
  it('never names senders in a direct chat', () => {
    const timeline = buildTimeline([message(1), message(2)], 1, false)
    expect(timeline.filter((e) => e.kind === 'message').every((e) => e.kind === 'message' && !e.showSender)).toBe(true)
  })
})

describe('givenName', () => {
  it('uses the last word of a Vietnamese name, unless the identity is masked', () => {
    expect(givenName('Phạm Ngọc Lan', false)).toBe('Lan')
    expect(givenName('Lan', false)).toBe('Lan')
    expect(givenName('[Người dùng đã xóa]', true)).toBe('[Người dùng đã xóa]')
  })
})

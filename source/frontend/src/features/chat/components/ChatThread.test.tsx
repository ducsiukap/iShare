import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import '@/shared/i18n'
import { ApiError } from '@/shared/api'
import { ChatThread } from './ChatThread'
import { msg, wrap } from './chatTestKit'
import type { ConversationDetail, MessageView } from '../types'

const h = vi.hoisted(() => ({ apiFetch: vi.fn(), toast: vi.fn() }))
vi.mock('@/shared/api', async (original) => ({ ...(await original<typeof import('@/shared/api')>()), apiFetch: h.apiFetch }))
vi.mock('@/shared/auth', () => ({ useSession: () => ({ user: { id: 1 }, status: 'ready' }) }))
vi.mock('@/shared/sse', () => ({ useSseEvent: () => undefined }))
vi.mock('@/shared/ui', async (original) => ({ ...(await original<typeof import('@/shared/ui')>()), showToast: h.toast }))

const direct = (over: Partial<ConversationDetail> = {}): ConversationDetail => ({
  id: 101, type: 'DIRECT', name: 'Phạm Ngọc Lan', memberCount: null, memberStatus: 'ACTIVE', partnerStatus: 'ACTIVE', readOnly: false,
  leftAt: null, partnerId: 2, username: 'lan_12', avatarUrl: null, ...over,
})
const page = (items: MessageView[], nextCursor: string | null = null) => ({ items, nextCursor })

interface Server { detail?: ConversationDetail | ApiError; messages?: ReturnType<typeof page> | ApiError; send?: (content: string) => MessageView | Error }
let calls: Array<{ path: string; options?: { method?: string; body?: unknown; query?: Record<string, unknown> } }>
function serve(server: Server = {}) {
  h.apiFetch.mockImplementation(async (path: string, options?: { method?: string; body?: unknown; query?: Record<string, unknown> }) => {
    calls.push({ path, options })
    const reply = (value: unknown) => { if (value instanceof Error) throw value; return value }
    if (path === '/conversations/101' && !options?.method) return reply(server.detail ?? direct())
    if (path === '/conversations/101/messages' && !options?.method) return reply(server.messages ?? page([]))
    if (path === '/conversations/101/messages' && options?.method === 'POST') {
      const value = (server.send ?? ((content) => msg(99, { senderId: 1, content, receipt: { status: 'SENT', readers: [] } })))((options.body as { content: string }).content)
      return reply(value)
    }
    if (path === '/conversations/101/read') return undefined
    throw new Error(`unexpected ${path}`)
  })
}
const sentCalls = () => calls.filter((c) => c.options?.method === 'POST' && c.path.endsWith('/messages'))
const readCalls = () => calls.filter((c) => c.path.endsWith('/read'))
const input = () => screen.getByRole('textbox', { name: 'Nhập tin nhắn' }) as HTMLTextAreaElement
const open = async (name = 'Phạm Ngọc Lan') => { render(wrap(<ChatThread id={101} />).element); await screen.findByRole('heading', { level: 2, name }) }

beforeEach(() => { calls = []; h.apiFetch.mockReset(); h.toast.mockReset() })
afterEach(cleanup)

describe('ChatThread — opening a conversation', () => {
  it('shows the partner, oldest message first, and the receipt only under the newest', async () => {
    serve({ messages: page([
      msg(3, { senderId: 1, content: 'tin mới nhất', receipt: { status: 'SEEN', readers: [{ userId: 2, displayName: 'Phạm Ngọc Lan', avatarUrl: null }] } }),
      msg(2, { content: 'tin giữa' }), msg(1, { content: 'tin đầu' }),
    ]) })
    await open()
    expect(screen.getByRole('heading', { name: 'Phạm Ngọc Lan' })).toBeTruthy()
    expect(screen.getByText('@lan_12')).toBeTruthy()
    const log = screen.getByRole('log')
    expect(within(log).getAllByText(/^tin /).map((n) => n.textContent)).toEqual(['tin đầu', 'tin giữa', 'tin mới nhất'])
    expect(screen.getByRole('img', { name: 'Đã xem: Phạm Ngọc Lan' })).toBeTruthy()
    expect(screen.queryByText(/Đã gửi/)).toBeNull()
  })

  it('shows "Đã gửi" when nobody else has read the newest message', async () => {
    serve({ messages: page([msg(3, { senderId: 1, receipt: { status: 'SENT', readers: [] } })]) })
    await open()
    expect(screen.getByText(/Đã gửi/)).toBeTruthy()
  })

  it('invites the first message of a new conversation and hides nothing from the composer', async () => {
    serve()
    await open()
    expect(screen.getByText('Bắt đầu trò chuyện với Lan')).toBeTruthy()
    expect(screen.getByText('Tin nhắn chỉ là văn bản, tối đa 1.000 từ.')).toBeTruthy()
    expect(input()).toBeTruthy()
  })

  it('writes the read marker for the newest message of someone else, and only once', async () => {
    serve({ messages: page([msg(8), msg(7)]) })
    await open()
    await waitFor(() => expect(readCalls()).toHaveLength(1))
    expect(readCalls()[0].options).toMatchObject({ method: 'POST', body: { lastMessageId: 8 } })
    await new Promise((resolve) => setTimeout(resolve, 50))
    expect(readCalls()).toHaveLength(1)
  })

  it('does not write a marker when the newest message is mine', async () => {
    serve({ messages: page([msg(8, { senderId: 1 }), msg(7)]) })
    await open()
    await new Promise((resolve) => setTimeout(resolve, 50))
    expect(readCalls()).toHaveLength(0)
  })

  it('shows "Nội dung không tồn tại" for a conversation the viewer does not belong to', async () => {
    serve({ detail: new ApiError(404, 'Không tìm thấy', null), messages: new ApiError(404, 'Không tìm thấy', null) })
    render(wrap(<ChatThread id={101} />).element)
    expect(await screen.findByText('Nội dung không tồn tại')).toBeTruthy()
    expect(screen.queryByRole('textbox')).toBeNull()
  })

  it('offers a retry when the conversation cannot be loaded', async () => {
    serve({ detail: new ApiError(500, 'x', null) })
    render(wrap(<ChatThread id={101} />).element)
    expect(await screen.findByText('Chưa tải được cuộc trò chuyện.')).toBeTruthy()
    expect(screen.getByRole('button', { name: 'Thử lại' })).toBeTruthy()
  })

  it('replaces the composer with the reason when the partner account was deleted', async () => {
    serve({ detail: direct({ partnerStatus: 'DELETED', name: '[Người dùng đã xóa]', username: null, readOnly: true }), messages: page([msg(1)]) })
    await open('[Người dùng đã xóa]')
    expect(screen.getByText('Tài khoản này đã bị xóa nên bạn không gửi tin được.')).toBeTruthy()
    expect(screen.queryByRole('textbox')).toBeNull()
  })

  it('tells a former member that the history stops when they left', async () => {
    serve({ detail: direct({ type: 'GROUP', name: 'Ôn thi Toán', memberStatus: 'LEFT', partnerStatus: null, readOnly: true, leftAt: '2026-12-05T03:00:00Z', partnerId: null, username: null }), messages: page([msg(1)]) })
    await open('Ôn thi Toán')
    expect(screen.getByText(/Bạn đã rời nhóm lúc/)).toBeTruthy()
    expect(screen.getByText('Bạn đã rời nhóm chat này nên chỉ đọc được tin tới lúc rời.')).toBeTruthy()
  })
})

describe('ChatThread — sending', () => {
  it('sends the text, shows the stored message and clears the box', async () => {
    serve()
    await open()
    fireEvent.change(input(), { target: { value: 'Mai ôn thi nhé 😀' } })
    fireEvent.keyDown(input(), { key: 'Enter' })
    expect(await screen.findByText('Mai ôn thi nhé 😀')).toBeTruthy()
    expect(sentCalls()).toHaveLength(1)
    expect(sentCalls()[0].options?.body).toEqual({ content: 'Mai ôn thi nhé 😀' })
    await waitFor(() => expect(input().value).toBe(''))
    expect(screen.queryByRole('alert')).toBeNull()
  })

  it('refuses an empty message without calling the server', async () => {
    serve()
    await open()
    fireEvent.keyDown(input(), { key: 'Enter' })
    expect((await screen.findByRole('alert')).textContent).toContain('Tin nhắn không được để trống.')
    expect(input().getAttribute('aria-invalid')).toBe('true')
    expect(sentCalls()).toHaveLength(0)
  })

  it('refuses more than 1,000 words, shows the counter while typing, and keeps the text', async () => {
    serve()
    await open()
    const long = 'từ '.repeat(1001)
    fireEvent.change(input(), { target: { value: long } })
    expect((await screen.findByRole('alert')).textContent).toContain('Tin nhắn dài hơn 1.000 từ. Bạn rút gọn rồi gửi lại.')
    expect(screen.getByText('1.001/1.000 từ')).toBeTruthy()
    fireEvent.keyDown(input(), { key: 'Enter' })
    await new Promise((resolve) => setTimeout(resolve, 30))
    expect(sentCalls()).toHaveLength(0)
    expect(input().value).toBe(long)
    fireEvent.change(input(), { target: { value: 'ngắn lại rồi' } })
    await waitFor(() => expect(screen.queryByRole('alert')).toBeNull())
  })

  it('on "sending too fast" keeps the text, explains it and locks the box for the time the server asks', async () => {
    serve({ send: () => new ApiError(429, 'Bạn gửi quá nhanh.', { retryAfterSeconds: 1 }) })
    await open()
    fireEvent.change(input(), { target: { value: 'tin thứ 31' } })
    fireEvent.keyDown(input(), { key: 'Enter' })
    expect((await screen.findByRole('alert')).textContent).toContain('Bạn gửi quá nhanh. Đợi một chút rồi gửi tiếp nhé (tối đa 30 tin trong 60 giây).')
    expect(input().value).toBe('tin thứ 31')
    expect(input().disabled).toBe(true)
    await waitFor(() => expect(input().disabled).toBe(false), { timeout: 2500 })
    expect(input().value).toBe('tin thứ 31')
    expect(screen.queryByRole('alert')).toBeNull()
  })

  it('on a busy system keeps the text and offers "Gửi lại" in a toast that really resends', async () => {
    let attempts = 0
    serve({ send: (content) => (++attempts === 1 ? new ApiError(403, 'bận', { featureDisabled: true }) : msg(99, { senderId: 1, content })) })
    await open()
    fireEvent.change(input(), { target: { value: 'gửi sau nhé' } })
    fireEvent.keyDown(input(), { key: 'Enter' })
    await waitFor(() => expect(h.toast).toHaveBeenCalled())
    const toast = h.toast.mock.calls[0][0]
    expect(toast).toMatchObject({ message: 'Hệ thống đang bận, vui lòng thử lại sau', tone: 'danger' })
    expect(input().value).toBe('gửi sau nhé')
    toast.action.onClick()
    expect(await screen.findByText('gửi sau nhé')).toBeTruthy()
    expect(sentCalls()).toHaveLength(2)
    await waitFor(() => expect(input().value).toBe(''))
  })

  it('shows the field error the server sends for the message text', async () => {
    serve({ send: () => new ApiError(400, 'x', { errors: [{ field: 'content', message: 'Tin nhắn không được để trống.' }] }) })
    await open()
    fireEvent.change(input(), { target: { value: 'ok' } })
    fireEvent.keyDown(input(), { key: 'Enter' })
    expect((await screen.findByRole('alert')).textContent).toContain('Tin nhắn không được để trống.')
    expect(input().value).toBe('ok')
  })

  it('reloads the header when the server says the conversation can no longer be written to', async () => {
    serve({ send: () => new ApiError(403, 'x', null) })
    await open()
    fireEvent.change(input(), { target: { value: 'hi' } })
    fireEvent.keyDown(input(), { key: 'Enter' })
    await waitFor(() => expect(calls.filter((c) => c.path === '/conversations/101' && !c.options?.method).length).toBeGreaterThan(1))
    expect(input().value).toBe('hi')
  })
})

import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes, useLocation } from 'react-router'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import '@/shared/i18n'
import { ApiError } from '@/shared/api'
import { ConversationList } from './ConversationList'
import { StartChatButton } from './StartChatButton'
import type { ConversationSummary } from '../types'

const h = vi.hoisted(() => ({ apiFetch: vi.fn(), toast: vi.fn(), sse: new Map<string, (data: unknown) => void>() }))
vi.mock('@/shared/api', async (original) => ({ ...(await original<typeof import('@/shared/api')>()), apiFetch: h.apiFetch }))
vi.mock('@/shared/auth', () => ({ useSession: () => ({ user: { id: 1 }, status: 'ready' }) }))
vi.mock('@/shared/sse', () => ({ useSseEvent: (name: string, handler: (data: unknown) => void) => { h.sse.set(name, handler) } }))
vi.mock('@/shared/ui', async (original) => ({ ...(await original<typeof import('@/shared/ui')>()), showToast: h.toast }))

const row = (id: number, over: Partial<ConversationSummary> = {}): ConversationSummary => ({
  id, type: 'DIRECT', name: `Người ${id}`, avatarUrl: null, lastMessage: `tin ${id}`, lastMessageRecalled: false, lastMessageMine: false,
  lastMessageAt: '2026-12-06T03:01:00Z', unread: false, muted: false, ...over,
})
function Where() { const l = useLocation(); return <p data-testid="where">{l.pathname}</p> }
function mount(ui = <ConversationList activeId={null} />) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } })
  render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={['/messages']}>
        <Routes><Route path="*" element={<>{ui}<Where /></>} /></Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  )
  return client
}
const inbox = (items: ConversationSummary[], nextCursor: string | null = null) => ({ items, nextCursor })

beforeEach(() => { h.apiFetch.mockReset(); h.toast.mockReset(); h.sse.clear() })
afterEach(cleanup)

describe('ConversationList', () => {
  it('lists conversations with "Bạn:" for my last message, the recalled text and the unread dot', async () => {
    h.apiFetch.mockResolvedValue(inbox([
      row(1, { unread: true, lastMessage: 'Mai ôn thi nhé' }),
      row(2, { lastMessageMine: true, lastMessage: 'Cảm ơn mọi người' }),
      row(3, { lastMessage: null, lastMessageRecalled: true }),
    ]))
    mount()
    expect(await screen.findByText('Mai ôn thi nhé')).toBeTruthy()
    expect(screen.getByText('Bạn: Cảm ơn mọi người')).toBeTruthy()
    expect(screen.getByText('Tin nhắn đã bị thu hồi')).toBeTruthy()
    expect(screen.getAllByRole('img', { name: 'Có tin chưa đọc' })).toHaveLength(1)
    expect(within(screen.getByRole('navigation', { name: 'Hộp thư' })).getAllByRole('link').map((a) => a.getAttribute('href'))).toEqual(['/messages/1', '/messages/2', '/messages/3'])
    expect(screen.getByRole('heading', { level: 1, name: 'Tin nhắn' })).toBeTruthy()
  })

  it('marks the open conversation as current', async () => {
    h.apiFetch.mockResolvedValue(inbox([row(1), row(2)]))
    mount(<ConversationList activeId={2} />)
    await screen.findByText('tin 1')
    expect(screen.getByRole('link', { name: /Người 2/ }).getAttribute('aria-current')).toBe('true')
    expect(screen.getByRole('link', { name: /Người 1/ }).getAttribute('aria-current')).toBeNull()
  })

  it('says there is nothing yet and where to start', async () => {
    h.apiFetch.mockResolvedValue(inbox([]))
    mount()
    expect(await screen.findByText('Chưa có cuộc trò chuyện nào')).toBeTruthy()
    expect(screen.getByText('Nhắn tin từ trang hồ sơ của một người, hoặc tạo nhóm chat.')).toBeTruthy()
  })

  it('shows the busy message with a working retry', async () => {
    h.apiFetch.mockRejectedValueOnce(new ApiError(403, 'bận', { featureDisabled: true })).mockResolvedValue(inbox([row(1)]))
    mount()
    expect(await screen.findByText('Hệ thống đang bận, vui lòng thử lại sau')).toBeTruthy()
    expect(screen.getByText('Chưa tải được hộp thư.')).toBeTruthy()
    fireEvent.click(screen.getByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByText('tin 1')).toBeTruthy()
  })

  it('loads the next page of 20 when asked', async () => {
    h.apiFetch.mockImplementation(async (_path: string, options?: { query?: { cursor?: string } }) =>
      options?.query?.cursor ? inbox([row(21)]) : inbox([row(1)], 'c1'))
    mount()
    await screen.findByText('tin 1')
    fireEvent.click(screen.getByRole('button', { name: 'Tải thêm cuộc trò chuyện' }))
    expect(await screen.findByText('tin 21')).toBeTruthy()
    expect(h.apiFetch.mock.calls.at(-1)?.[1]).toMatchObject({ query: { cursor: 'c1' } })
  })

  it('moves a conversation to the top when a new message arrives over SSE', async () => {
    h.apiFetch.mockResolvedValue(inbox([row(1), row(2)]))
    mount()
    await screen.findByText('tin 2')
    h.sse.get('chat.message')!({ id: 50, conversationId: 2, senderId: 9, senderDisplayName: 'X', senderAvatarUrl: null, senderState: 'active', content: 'vừa đến', sentAt: '2026-12-06T04:00:00Z', recalled: false, receipt: null })
    await screen.findByText('vừa đến')
    const links = within(screen.getByRole('navigation', { name: 'Hộp thư' })).getAllByRole('link')
    expect(links[0].getAttribute('href')).toBe('/messages/2')
    expect(screen.getAllByRole('img', { name: 'Có tin chưa đọc' })).toHaveLength(1)
  })

  it('reloads the inbox when the message belongs to a conversation it does not know yet', async () => {
    h.apiFetch.mockResolvedValue(inbox([row(1)]))
    mount()
    await screen.findByText('tin 1')
    const before = h.apiFetch.mock.calls.length
    h.sse.get('chat.message')!({ id: 50, conversationId: 77, senderId: 9, senderDisplayName: 'X', senderAvatarUrl: null, senderState: 'active', content: 'cuộc mới', sentAt: '2026-12-06T04:00:00Z', recalled: false, receipt: null })
    await waitFor(() => expect(h.apiFetch.mock.calls.length).toBeGreaterThan(before))
  })
})

describe('people search', () => {
  it('finds people after a pause in typing, then opens the 1-1 chat', async () => {
    h.apiFetch.mockImplementation(async (path: string, options?: { query?: { q?: string }; body?: { userId: number } }) => {
      if (path === '/conversations') return inbox([row(1)])
      if (path === '/search/suggest') return options?.query?.q === 'lan' ? { users: [{ userId: 5, username: 'lan_12', displayName: 'Phạm Ngọc Lan', avatarUrl: null }] } : { users: [] }
      if (path === '/conversations/direct') return { id: 303 }
      throw new Error(path)
    })
    mount()
    await screen.findByText('tin 1')
    const box = screen.getByRole('textbox', { name: 'Tìm người để nhắn tin' })
    fireEvent.change(box, { target: { value: 'l' } })
    fireEvent.change(box, { target: { value: 'lan' } })
    // Chưa hết nhịp gõ thì chưa hỏi server.
    expect(h.apiFetch.mock.calls.filter(([p]) => p === '/search/suggest')).toHaveLength(0)
    const person = await screen.findByRole('button', { name: /Phạm Ngọc Lan/ }, { timeout: 2000 })
    expect(h.apiFetch.mock.calls.filter(([p]) => p === '/search/suggest').map(([, o]) => o.query.q)).toEqual(['lan'])
    fireEvent.click(person)
    await waitFor(() => expect(screen.getByTestId('where').textContent).toBe('/messages/303'))
    expect(h.apiFetch).toHaveBeenCalledWith('/conversations/direct', expect.objectContaining({ method: 'POST', body: { userId: 5 } }))
  })

  it('says when nobody matches', async () => {
    h.apiFetch.mockImplementation(async (path: string) => (path === '/conversations' ? inbox([row(1)]) : { users: [] }))
    mount()
    await screen.findByText('tin 1')
    fireEvent.change(screen.getByRole('textbox', { name: 'Tìm người để nhắn tin' }), { target: { value: 'zzz' } })
    expect(await screen.findByText('Không tìm thấy người nào.', undefined, { timeout: 2000 })).toBeTruthy()
  })

  it('tells the user when the chat cannot be opened (for example a banned account)', async () => {
    h.apiFetch.mockImplementation(async (path: string) => {
      if (path === '/conversations') return inbox([row(1)])
      if (path === '/search/suggest') return { users: [{ userId: 5, username: 'lan_12', displayName: 'Phạm Ngọc Lan', avatarUrl: null }] }
      throw new ApiError(403, 'x', null)
    })
    mount()
    await screen.findByText('tin 1')
    fireEvent.change(screen.getByRole('textbox', { name: 'Tìm người để nhắn tin' }), { target: { value: 'lan' } })
    fireEvent.click(await screen.findByRole('button', { name: /Phạm Ngọc Lan/ }, { timeout: 2000 }))
    await waitFor(() => expect(h.toast).toHaveBeenCalledWith({ message: 'Chưa mở được cuộc trò chuyện. Vui lòng thử lại.', tone: 'danger' }))
    expect(screen.getByTestId('where').textContent).toBe('/messages')
  })
})

describe('StartChatButton (profile page)', () => {
  it('opens or creates the 1-1 chat and goes to it', async () => {
    h.apiFetch.mockResolvedValue({ id: 909 })
    mount(<StartChatButton userId={7} />)
    fireEvent.click(screen.getByRole('button', { name: 'Nhắn tin' }))
    await waitFor(() => expect(screen.getByTestId('where').textContent).toBe('/messages/909'))
    expect(h.apiFetch).toHaveBeenCalledWith('/conversations/direct', expect.objectContaining({ method: 'POST', body: { userId: 7 } }))
  })

  it('stays on the profile and says so when the chat cannot be opened', async () => {
    h.apiFetch.mockRejectedValue(new ApiError(403, 'x', null))
    mount(<StartChatButton userId={7} />)
    fireEvent.click(screen.getByRole('button', { name: 'Nhắn tin' }))
    await waitFor(() => expect(h.toast).toHaveBeenCalledWith({ message: 'Chưa mở được cuộc trò chuyện. Vui lòng thử lại.', tone: 'danger' }))
    expect(screen.getByTestId('where').textContent).toBe('/messages')
  })
})

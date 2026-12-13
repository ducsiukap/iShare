import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ChatUnreadBadge } from './ChatUnreadBadge'
import { NewMessagePopupHost } from './NewMessagePopupHost'

const f = vi.hoisted(() => ({
  getChatUnreadCount: vi.fn(),
  listeners: new Map<string, Set<(data: unknown) => void>>(),
  navigate: vi.fn(),
  generation: 1,
  session: {
    epoch: 'epoch-1',
    status: 'ready' as 'ready' | 'guest',
    user: { id: 10, username: 'lan', displayName: 'Lan', role: 'USER' as const },
    access: { destination: 'APP' as const },
  },
}))

vi.mock('../api', () => ({
  getChatUnreadCount: f.getChatUnreadCount,
}))

vi.mock('react-router', async (importOriginal) => {
  const actual = await importOriginal<typeof import('react-router')>()
  return {
    ...actual,
    useNavigate: () => f.navigate,
  }
})

vi.mock('@/shared/auth', () => ({
  useSession: () => f.session,
}))

vi.mock('@/shared/authCoordinator', () => ({
  authCoordinator: {
    getSession: () => f.session,
    captureGeneration: () => f.generation,
  },
}))

vi.mock('@/shared/sse', async () => {
  const React = await import('react')
  return {
    useSseEvent: (name: string, handler: (data: unknown) => void) => {
      React.useEffect(() => {
        let set = f.listeners.get(name)
        if (!set) f.listeners.set(name, (set = new Set()))
        set.add(handler)
        return () => {
          set?.delete(handler)
        }
      }, [name, handler])
    },
  }
})

function emitSse(name: string, data: unknown) {
  for (const fn of f.listeners.get(name) ?? []) {
    fn(data)
  }
}

beforeEach(() => {
  f.listeners.clear()
  f.getChatUnreadCount.mockReset()
  f.navigate.mockReset()
  f.session.epoch = 'epoch-1'
  f.session.status = 'ready'
})

afterEach(() => {
  vi.useRealTimers()
  cleanup()
})

describe('ChatUnreadBadge and NewMessagePopupHost', () => {
  it('loads chat unread count, updates via SSE, and navigates on click', async () => {
    f.getChatUnreadCount.mockResolvedValue({ unreadConversations: 2 })

    render(
      <MemoryRouter>
        <ChatUnreadBadge />
      </MemoryRouter>,
    )

    await waitFor(() => expect(screen.getByText('2')).toBeTruthy())

    act(() => {
      emitSse('notification.chat', { unreadConversations: 4 })
    })
    expect(screen.getByText('4')).toBeTruthy()

    const btn = screen.getByRole('button', { name: /tin nhắn/i })
    fireEvent.click(btn)
    expect(f.navigate).toHaveBeenCalledWith('/messages')
  })

  it('shows popup on notification.chat, auto-dismisses after 5s, and suppresses when already in conversation', async () => {
    vi.useFakeTimers()
    f.getChatUnreadCount.mockResolvedValue({ unreadConversations: 1 })

    render(
      <MemoryRouter initialEntries={['/']}>
        <NewMessagePopupHost />
      </MemoryRouter>,
    )

    act(() => {
      emitSse('notification.chat', {
        unreadConversations: 1,
        popup: {
          conversationId: 88,
          messageId: 1,
          senderName: 'Minh',
          avatarUrl: null,
          preview: 'Hẹn gặp lúc 3h nhé',
        },
      })
    })

    expect(screen.getByRole('status')).toBeTruthy()
    expect(screen.getByText('Minh')).toBeTruthy()
    expect(screen.getByText('Hẹn gặp lúc 3h nhé')).toBeTruthy()

    act(() => {
      vi.advanceTimersByTime(5000)
    })
    expect(screen.queryByRole('status')).toBeNull()

    // Now render while already viewing /messages/88: popup must stay suppressed
    cleanup()
    render(
      <MemoryRouter initialEntries={['/messages/88']}>
        <NewMessagePopupHost />
      </MemoryRouter>,
    )
    act(() => {
      emitSse('notification.chat', {
        unreadConversations: 1,
        popup: {
          conversationId: 88,
          messageId: 2,
          senderName: 'Minh',
          avatarUrl: null,
          preview: 'Tin nhắn trong phòng đang mở',
        },
      })
    })
    expect(screen.queryByRole('status')).toBeNull()
  })
})

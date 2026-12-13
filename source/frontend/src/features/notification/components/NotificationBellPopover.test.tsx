import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import { toastManager } from '@/shared/ui'
import { NotificationBellPopover } from './NotificationBellPopover'

const f = vi.hoisted(() => ({
  getUnreadCount: vi.fn(),
  loadNotifications: vi.fn(),
  markNotificationRead: vi.fn(),
  markAllNotificationsRead: vi.fn(),
  resolveNotificationTarget: vi.fn(),
  respondToProposal: vi.fn(),
  navigate: vi.fn(),
  toastShow: vi.fn(),
  generation: 1,
  session: {
    epoch: 'epoch-1',
    status: 'ready' as 'ready' | 'guest',
    user: { id: 10, username: 'lan', displayName: 'Lan', role: 'USER' as const },
    access: { destination: 'APP' as const },
  },
}))

vi.mock('../api', () => ({
  getUnreadCount: f.getUnreadCount,
  loadNotifications: f.loadNotifications,
  markNotificationRead: f.markNotificationRead,
  markAllNotificationsRead: f.markAllNotificationsRead,
  resolveNotificationTarget: f.resolveNotificationTarget,
  respondToProposal: f.respondToProposal,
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

vi.mock('@/shared/sse', () => ({
  useSseEvent: () => {},
}))

beforeEach(() => {
  f.generation = 1
  f.session.epoch = 'epoch-1'
  f.session.status = 'ready'
  f.getUnreadCount.mockReset()
  f.loadNotifications.mockReset()
  f.markNotificationRead.mockReset()
  f.markAllNotificationsRead.mockReset()
  f.resolveNotificationTarget.mockReset()
  f.respondToProposal.mockReset()
  f.navigate.mockReset()
  f.toastShow.mockReset()
  vi.spyOn(toastManager, 'add').mockImplementation(f.toastShow)
})

afterEach(() => {
  cleanup()
})

describe('NotificationBellPopover', () => {
  it('opens without marking read, marks read before target resolution, and handles 404 toast', async () => {
    f.getUnreadCount.mockResolvedValue({ count: 2 })
    f.loadNotifications.mockResolvedValueOnce({
      items: [
        {
          id: 101,
          type: 'COMMENT_MENTION',
          actor: { id: 2, username: 'minh', displayName: 'Minh', avatarUrl: null },
          text: 'Minh đã nhắc đến bạn trong một bình luận',
          occurredAt: '2026-12-13T03:00:00Z',
          isRead: false,
          proposal: null,
        },
        {
          id: 102,
          type: 'POST_UPVOTED',
          actor: { id: 3, username: 'hoa', displayName: 'Hoa', avatarUrl: null },
          text: 'Hoa đã bình chọn tích cực bài viết của bạn',
          occurredAt: '2026-12-13T02:00:00Z',
          isRead: false,
          proposal: null,
        },
      ],
      nextCursor: null,
      unreadCount: 2,
    })

    const callOrder: string[] = []
    f.markNotificationRead.mockImplementation(async (id: number) => {
      callOrder.push(`markRead:${id}`)
      return { id, isRead: true, unreadCount: 1 }
    })
    f.resolveNotificationTarget.mockImplementation(async (id: number) => {
      callOrder.push(`target:${id}`)
      throw new ApiError(404, 'Không tìm thấy đích', null)
    })

    render(
      <MemoryRouter>
        <NotificationBellPopover />
      </MemoryRouter>,
    )

    const bellBtn = await screen.findByRole('button', { name: /thông báo/i })
    await waitFor(() => expect(f.getUnreadCount).toHaveBeenCalledTimes(1))
    expect(f.loadNotifications).not.toHaveBeenCalled()

    await act(async () => {
      fireEvent.click(bellBtn)
    })

    await screen.findByText('Minh đã nhắc đến bạn trong một bình luận')
    expect(f.loadNotifications).toHaveBeenCalledWith('bell')
    expect(f.markNotificationRead).not.toHaveBeenCalled()
    expect(f.markAllNotificationsRead).not.toHaveBeenCalled()

    const firstRow = screen.getByText('Minh đã nhắc đến bạn trong một bình luận').closest('button')!
    await act(async () => {
      fireEvent.click(firstRow)
    })

    expect(callOrder).toEqual(['markRead:101', 'target:101'])
    expect(f.toastShow).toHaveBeenCalledTimes(1)
    expect(f.navigate).not.toHaveBeenCalled()

    // Badge decremented to 1 because markNotificationRead succeeded before 404 target
    await waitFor(() => expect(screen.getByText('1')).toBeTruthy())
  })

  it('marks all notifications read and ignores stale responses after epoch change', async () => {
    f.getUnreadCount.mockResolvedValue({ count: 1 })
    let resolveLoad!: (v: unknown) => void
    f.loadNotifications.mockImplementationOnce(
      () =>
        new Promise((res) => {
          resolveLoad = res
        }),
    )

    render(
      <MemoryRouter>
        <NotificationBellPopover />
      </MemoryRouter>,
    )

    const bellBtn = await screen.findByRole('button', { name: /thông báo/i })
    await act(async () => {
      fireEvent.click(bellBtn)
    })

    // Simulate logout/login epoch change before loadNotifications resolves
    f.session.epoch = 'epoch-2'
    await act(async () => {
      resolveLoad({
        items: [
          {
            id: 999,
            type: 'COMMENT_MENTION',
            actor: null,
            text: 'Stale notification',
            occurredAt: '2026-12-13T01:00:00Z',
            isRead: false,
            proposal: null,
          },
        ],
        nextCursor: null,
        unreadCount: 1,
      })
    })
    expect(screen.queryByText('Stale notification')).toBeNull()

    // Now test markAllRead in fresh epoch
    f.loadNotifications.mockResolvedValueOnce({
      items: [
        {
          id: 201,
          type: 'COMMENT_MENTION',
          actor: null,
          text: 'Thông báo mới',
          occurredAt: '2026-12-13T03:30:00Z',
          isRead: false,
          proposal: null,
        },
      ],
      nextCursor: null,
      unreadCount: 1,
    })
    f.markAllNotificationsRead.mockResolvedValueOnce({ markedCount: 1, unreadCount: 0 })

    cleanup()
    render(
      <MemoryRouter>
        <NotificationBellPopover />
      </MemoryRouter>,
    )
    const freshBell = await screen.findByRole('button', { name: /thông báo/i })
    await act(async () => {
      fireEvent.click(freshBell)
    })
    await screen.findByText('Thông báo mới')

    const markAllBtn = screen.getByRole('button', { name: /đánh dấu tất cả/i })
    await act(async () => {
      fireEvent.click(markAllBtn)
    })

    expect(f.markAllNotificationsRead).toHaveBeenCalledTimes(1)
    expect((markAllBtn as HTMLButtonElement).disabled).toBe(true)
  })
})

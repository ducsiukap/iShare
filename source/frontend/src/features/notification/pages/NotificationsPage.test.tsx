import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import { toastManager } from '@/shared/ui'
import NotificationsPage from './NotificationsPage'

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

describe('NotificationsPage', () => {
  it('renders 5 proposal states with stopPropagation and keyset loadMore', async () => {
    f.loadNotifications
      .mockResolvedValueOnce({
        items: [
          {
            id: 1,
            type: 'SUCCESSION_PROPOSED',
            actor: { id: 2, username: 'an', displayName: 'An', avatarUrl: null },
            text: 'An đề xuất bạn làm Trưởng nhóm',
            occurredAt: '2026-12-13T03:00:00Z',
            isRead: false,
            proposal: { id: 501, state: 'pending', choice: null, canRespond: true },
          },
          {
            id: 2,
            type: 'SUCCESSION_PROPOSED',
            actor: null,
            text: 'Đề xuất đã chấp nhận',
            occurredAt: '2026-12-12T03:00:00Z',
            isRead: true,
            proposal: { id: 502, state: 'answered', choice: 'accepted', canRespond: false },
          },
          {
            id: 3,
            type: 'SUCCESSION_PROPOSED',
            actor: null,
            text: 'Đề xuất đã từ chối',
            occurredAt: '2026-12-11T03:00:00Z',
            isRead: true,
            proposal: { id: 503, state: 'answered', choice: 'rejected', canRespond: false },
          },
          {
            id: 4,
            type: 'SUCCESSION_PROPOSED',
            actor: null,
            text: 'Đề xuất đã hết hạn',
            occurredAt: '2026-12-10T03:00:00Z',
            isRead: true,
            proposal: { id: 504, state: 'expired', choice: null, canRespond: false },
          },
          {
            id: 5,
            type: 'SUCCESSION_PROPOSED',
            actor: null,
            text: 'Đề xuất không còn hiệu lực',
            occurredAt: '2026-12-09T03:00:00Z',
            isRead: true,
            proposal: { id: 505, state: 'invalid', choice: null, canRespond: false },
          },
        ],
        nextCursor: 'cursor-1',
        unreadCount: 1,
      })
      .mockResolvedValueOnce({
        items: [
          {
            id: 6,
            type: 'FIRST_PUBLIC_POST',
            actor: { id: 3, username: 'binh', displayName: 'Bình', avatarUrl: null },
            text: 'Bình vừa đăng bài viết công khai đầu tiên',
            occurredAt: '2026-12-08T03:00:00Z',
            isRead: true,
            proposal: null,
          },
        ],
        nextCursor: null,
        unreadCount: 1,
      })

    f.respondToProposal.mockResolvedValueOnce({ id: 501, state: 'ACCEPTED' })

    render(
      <MemoryRouter>
        <NotificationsPage />
      </MemoryRouter>,
    )

    await screen.findByText('An đề xuất bạn làm Trưởng nhóm')
    expect(screen.getByText('Đề xuất đã hết hạn')).toBeTruthy()
    expect(screen.getByText('Đề xuất không còn hiệu lực')).toBeTruthy()

    // Click Accept on pending proposal: must NOT trigger markNotificationRead (stopPropagation)
    const acceptBtns = screen.getAllByRole('button', { name: /chấp nhận/i })
    expect(acceptBtns.length).toBe(2)
    await act(async () => {
      fireEvent.click(acceptBtns[0])
    })

    expect(f.respondToProposal).toHaveBeenCalledWith(501, 'accept')
    expect(f.markNotificationRead).not.toHaveBeenCalled()

    // Keyset loadMore
    const loadMoreBtn = screen.getByRole('button', { name: /tải thêm/i })
    await act(async () => {
      fireEvent.click(loadMoreBtn)
    })

    await screen.findByText('Bình vừa đăng bài viết công khai đầu tiên')
    expect(f.loadNotifications).toHaveBeenNthCalledWith(2, 'page', 'cursor-1')
  })

  it('transitions proposal to invalid on 403 or 409', async () => {
    f.loadNotifications.mockResolvedValueOnce({
      items: [
        {
          id: 10,
          type: 'SUCCESSION_PROPOSED',
          actor: null,
          text: 'Đề xuất cũ',
          occurredAt: '2026-12-13T03:00:00Z',
          isRead: false,
          proposal: { id: 601, state: 'pending', choice: null, canRespond: true },
        },
      ],
      nextCursor: null,
      unreadCount: 1,
    })
    f.respondToProposal.mockRejectedValueOnce(new ApiError(409, 'Đã xử lý', null))

    render(
      <MemoryRouter>
        <NotificationsPage />
      </MemoryRouter>,
    )

    await screen.findByText('Đề xuất cũ')
    const rejectBtn = screen.getByRole('button', { name: /từ chối/i })
    await act(async () => {
      fireEvent.click(rejectBtn)
    })

    expect(f.respondToProposal).toHaveBeenCalledWith(601, 'decline')
    expect((screen.getByRole('button', { name: /từ chối/i }) as HTMLButtonElement).disabled).toBe(true)
    expect(screen.getByText('Đề xuất không còn hiệu lực.')).toBeTruthy()
  })
})

import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import GroupsPage from './GroupsPage'

const f = vi.hoisted(() => ({
  listGroups: vi.fn(),
  joinGroup: vi.fn(),
  session: {
    epoch: 'guest',
    status: 'guest' as 'guest' | 'ready',
    user: null as { id: number; username: string; displayName: string } | null,
    access: { destination: 'APP' },
  },
}))

vi.mock('../api', () => ({
  listGroups: f.listGroups,
  joinGroup: f.joinGroup,
}))

vi.mock('@/shared/auth', () => ({ useSession: () => f.session }))

afterEach(() => {
  cleanup()
})

beforeEach(() => {
  f.listGroups.mockReset()
  f.joinGroup.mockReset()
  f.session = {
    epoch: 'guest',
    status: 'guest',
    user: null,
    access: { destination: 'APP' },
  }
})

it('renders guest directory with public-only subtitle, login-to-join CTA, and hides memberCount', async () => {
  f.listGroups.mockResolvedValue({
    items: [
      {
        id: 1,
        name: 'Ôn thi Toán',
        description: 'Trao đổi Toán lớp 11',
        privacy: 'PUBLIC',
        modState: 'NORMAL',
        createdAt: '2026-11-01T00:00:00Z',
        memberCount: 42,
        viewerRole: null,
      },
    ],
    nextCursor: null,
  })

  render(
    <MemoryRouter>
      <GroupsPage />
    </MemoryRouter>,
  )

  expect(await screen.findByText('Ôn thi Toán')).toBeTruthy()
  expect(screen.getByText('Nhóm Public · nhóm tạo sau đứng trước')).toBeTruthy()
  expect(screen.getByRole('link', { name: 'Đăng nhập để tham gia' })).toBeTruthy()
  expect(screen.queryByText(/42 thành viên/)).toBeNull()
})

it('renders empty and error states cleanly', async () => {
  f.listGroups.mockResolvedValueOnce({ items: [], nextCursor: null })

  const { unmount } = render(
    <MemoryRouter>
      <GroupsPage />
    </MemoryRouter>,
  )

  expect(await screen.findByText('Chưa có nhóm nào')).toBeTruthy()
  unmount()

  f.listGroups.mockRejectedValueOnce(new ApiError(500, 'Lỗi máy chủ', null))
  render(
    <MemoryRouter>
      <GroupsPage />
    </MemoryRouter>,
  )

  expect(await screen.findByRole('button', { name: 'Thử lại' })).toBeTruthy()
})

it('loads next page with keyset cursor and allows authenticated member join', async () => {
  f.session = {
    epoch: 'user-1',
    status: 'ready',
    user: { id: 10, username: 'lan', displayName: 'Lan' },
    access: { destination: 'APP' },
  }
  f.listGroups
    .mockResolvedValueOnce({
      items: [
        {
          id: 2,
          name: 'CLB Vật lý',
          description: 'Thảo luận Vật lý',
          privacy: 'PUBLIC',
          modState: 'NORMAL',
          createdAt: '2026-11-02T00:00:00Z',
          memberCount: 5,
          viewerRole: null,
        },
      ],
      nextCursor: 'cursor-2',
    })
    .mockResolvedValueOnce({
      items: [
        {
          id: 1,
          name: 'Lớp 12A',
          description: 'Nhóm lớp',
          privacy: 'PRIVATE',
          modState: 'NORMAL',
          createdAt: '2026-11-01T00:00:00Z',
          memberCount: 38,
          viewerRole: 'MEMBER',
        },
      ],
      nextCursor: null,
    })
  f.joinGroup.mockResolvedValue({ state: 'JOINED', requestId: null, membershipId: 99, joinedAt: '2026-11-03T00:00:00Z' })

  render(
    <MemoryRouter>
      <GroupsPage />
    </MemoryRouter>,
  )

  expect(await screen.findByText('CLB Vật lý')).toBeTruthy()
  expect(screen.getByRole('link', { name: 'Tạo nhóm' })).toBeTruthy()

  fireEvent.click(screen.getByRole('button', { name: 'Tải thêm' }))
  await waitFor(() => expect(f.listGroups).toHaveBeenCalledWith('cursor-2'))
  expect(await screen.findByText('Lớp 12A')).toBeTruthy()
  expect(screen.getByText('Đã tham gia')).toBeTruthy()

  fireEvent.click(screen.getByRole('button', { name: 'Tham gia' }))
  await waitFor(() => expect(f.joinGroup).toHaveBeenCalledWith(2, {}))
})

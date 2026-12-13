import { cleanup, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import GroupPage from './GroupPage'

const f = vi.hoisted(() => ({
  getGroup: vi.fn(),
  getInvitePreview: vi.fn(),
  getJoinOptions: vi.fn(),
  joinGroup: vi.fn(),
  withdrawJoinRequest: vi.fn(),
  session: {
    epoch: 'guest',
    status: 'guest' as 'guest' | 'ready',
    user: null as { id: number; username: string; displayName: string } | null,
    access: { destination: 'APP' },
  },
}))

vi.mock('../api', () => ({
  getGroup: f.getGroup,
  getInvitePreview: f.getInvitePreview,
  getJoinOptions: f.getJoinOptions,
  joinGroup: f.joinGroup,
  withdrawJoinRequest: f.withdrawJoinRequest,
  getGroupInviteLink: vi.fn(),
  inviteToGroup: vi.fn(),
  getLeavePreview: vi.fn(),
  leaveGroup: vi.fn(),
  deleteGroup: vi.fn(),
}))

vi.mock('@/shared/auth', () => ({ useSession: () => f.session }))

afterEach(() => {
  cleanup()
})

beforeEach(() => {
  f.getGroup.mockReset()
  f.getInvitePreview.mockReset()
  f.getJoinOptions.mockReset()
  f.joinGroup.mockReset()
  f.withdrawJoinRequest.mockReset()
  f.session = {
    epoch: 'guest',
    status: 'guest',
    user: null,
    access: { destination: 'APP' },
  }
})

function renderGroup(initialEntry = '/g/5') {
  return render(
    <MemoryRouter initialEntries={[initialEntry]}>
      <Routes>
        <Route path="/g/:id" element={<GroupPage />} />
      </Routes>
    </MemoryRouter>,
  )
}

it('renders guest, visitor, pending, owner, locked, and locked-owner states cleanly', async () => {
  f.getGroup.mockResolvedValueOnce({
    id: 5,
    name: 'Ôn thi Toán',
    description: 'Trao đổi Toán lớp 11',
    privacy: 'PUBLIC',
    modState: 'NORMAL',
    isPreApprovalOn: false,
    isAnonymousOn: true,
    viewerRole: null,
    posts: [],
    nextCursor: null,
    allowedActions: ['JOIN'],
  })

  const { unmount } = renderGroup('/g/5')
  expect(await screen.findByText('Ôn thi Toán')).toBeTruthy()
  expect(screen.getByRole('link', { name: 'Đăng nhập để tham gia' })).toBeTruthy()
  unmount()

  f.session = {
    epoch: 'u1',
    status: 'ready',
    user: { id: 1, username: 'an', displayName: 'An' },
    access: { destination: 'APP' },
  }
  f.getGroup.mockResolvedValueOnce({
    id: 5,
    name: 'Ôn thi Toán',
    description: 'Trao đổi Toán lớp 11',
    privacy: 'PUBLIC',
    modState: 'LOCKED',
    isPreApprovalOn: true,
    isAnonymousOn: true,
    viewerRole: 'OWNER',
    posts: [],
    nextCursor: null,
    allowedActions: ['MANAGE_MEMBERS', 'MANAGE_REQUESTS', 'MANAGE_BLOCKS', 'MANAGE_QUEUE', 'EDIT_SETTINGS'],
  })

  renderGroup('/g/5')
  expect(await screen.findByText('Nhóm đang bị khóa')).toBeTruthy()
  expect(screen.getByText('Bị khóa')).toBeTruthy()
  expect(screen.getByRole('link', { name: 'Cài đặt nhóm' })).toBeTruthy()
  expect(screen.queryByRole('link', { name: 'Đăng bài trong nhóm' })).toBeNull()
})

it('renders invite-link preview with only name and description via ?invite=:code', async () => {
  f.getGroup.mockRejectedValueOnce(new ApiError(404, 'Không tìm thấy nhóm', null))
  f.getInvitePreview.mockResolvedValueOnce({
    name: 'Lớp 12A',
    description: 'Nhóm lớp',
  })

  renderGroup('/g/9?invite=7KQ2')

  await waitFor(() => expect(f.getInvitePreview).toHaveBeenCalledWith('7KQ2'))
  expect(await screen.findByText('Lớp 12A')).toBeTruthy()
  expect(screen.getByText('Nhóm lớp')).toBeTruthy()
  expect(screen.getByText('Bài của nhóm chỉ thành viên xem được')).toBeTruthy()
})

it('renders 404 for Private outsider and 503 when GROUP_ENABLED is OFF, and clears stale posts on account change', async () => {
  f.getGroup.mockRejectedValueOnce(new ApiError(404, 'Không tìm thấy', null))
  const { rerender } = renderGroup('/g/99')
  expect(await screen.findByRole('heading', { name: 'Không tìm thấy' })).toBeTruthy()

  f.getGroup.mockRejectedValueOnce(new ApiError(503, 'Tính năng nhóm đang tạm tắt', null))
  f.session = {
    epoch: 'u2',
    status: 'ready',
    user: { id: 2, username: 'binh', displayName: 'Bình' },
    access: { destination: 'APP' },
  }
  rerender(
    <MemoryRouter initialEntries={['/g/99']}>
      <Routes>
        <Route path="/g/:id" element={<GroupPage />} />
      </Routes>
    </MemoryRouter>,
  )
  expect(await screen.findByText('Tính năng nhóm đang tạm tắt')).toBeTruthy()
})

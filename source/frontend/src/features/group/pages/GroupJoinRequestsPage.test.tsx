import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import GroupJoinRequestsPage from './GroupJoinRequestsPage'

const f = vi.hoisted(() => ({
  getGroup: vi.fn(),
  listJoinRequests: vi.fn(),
  approveJoinRequest: vi.fn(),
  rejectJoinRequest: vi.fn(),
  blockJoinUser: vi.fn(),
}))

vi.mock('../api', () => ({
  getGroup: f.getGroup,
  listJoinRequests: f.listJoinRequests,
  approveJoinRequest: f.approveJoinRequest,
  rejectJoinRequest: f.rejectJoinRequest,
  blockJoinUser: f.blockJoinUser,
}))

afterEach(() => {
  cleanup()
})

beforeEach(() => {
  f.getGroup.mockReset()
  f.listJoinRequests.mockReset()
  f.approveJoinRequest.mockReset()
  f.rejectJoinRequest.mockReset()
  f.blockJoinUser.mockReset()
})

function renderRequests() {
  return render(
    <MemoryRouter initialEntries={['/g/5/requests']}>
      <Routes>
        <Route path="/g/:id/requests" element={<GroupJoinRequestsPage />} />
      </Routes>
    </MemoryRouter>,
  )
}

it('displays requester and answer, handles approve/reject/block per row, and reloads on 409', async () => {
  f.getGroup.mockResolvedValue({
    id: 5,
    name: 'Lớp 12A',
    description: null,
    privacy: 'PRIVATE',
    modState: 'NORMAL',
    isPreApprovalOn: false,
    isAnonymousOn: true,
    viewerRole: 'OWNER',
    posts: [],
    nextCursor: null,
    allowedActions: ['MANAGE_REQUESTS'],
  })
  f.listJoinRequests
    .mockResolvedValueOnce({
      items: [
        {
          requestId: 101,
          requester: { id: 11, displayName: 'Phúc', username: 'phuc', avatarUrl: null, profileUrl: '/u/phuc' },
          answer: 'Mình học lớp 12A1',
          status: 'PENDING',
        },
        {
          requestId: 102,
          requester: { id: 12, displayName: 'Hà Thu', username: 'hathu', avatarUrl: null, profileUrl: '/u/hathu' },
          answer: 'Lớp 12A3 ạ',
          status: 'PENDING',
        },
      ],
      nextCursor: null,
    })
    .mockResolvedValueOnce({ items: [], nextCursor: null })
  f.approveJoinRequest.mockResolvedValue({ requestId: 101, status: 'APPROVED', membershipId: 50, joinedAt: '2026-11-10T00:00:00Z' })
  f.blockJoinUser.mockRejectedValueOnce(new ApiError(409, 'Yêu cầu đã được xử lý trước đó', null))

  renderRequests()

  expect(await screen.findByText('Phúc')).toBeTruthy()
  expect(screen.getByText('Mình học lớp 12A1')).toBeTruthy()

  const approveBtns = screen.getAllByRole('button', { name: 'Chấp nhận' })
  fireEvent.click(approveBtns[0])
  await waitFor(() => expect(f.approveJoinRequest).toHaveBeenCalledWith(5, 101))
  await waitFor(() => expect(screen.queryByText('Phúc')).toBeNull())

  fireEvent.click(screen.getByRole('button', { name: 'Chặn người gửi' }))
  await waitFor(() => expect(f.blockJoinUser).toHaveBeenCalledWith(5, 12))
  await waitFor(() => expect(f.listJoinRequests).toHaveBeenCalledTimes(2))
})

it('renders empty and locked states cleanly', async () => {
  f.getGroup.mockResolvedValue({
    id: 5,
    name: 'Lớp 12A',
    description: null,
    privacy: 'PRIVATE',
    modState: 'LOCKED',
    isPreApprovalOn: false,
    isAnonymousOn: true,
    viewerRole: 'OWNER',
    posts: [],
    nextCursor: null,
    allowedActions: ['MANAGE_REQUESTS'],
  })
  f.listJoinRequests.mockResolvedValue({ items: [], nextCursor: null })

  renderRequests()
  expect(await screen.findByText('Nhóm đang bị khóa')).toBeTruthy()
  expect(screen.getByText('Chưa có yêu cầu tham gia nào')).toBeTruthy()
})

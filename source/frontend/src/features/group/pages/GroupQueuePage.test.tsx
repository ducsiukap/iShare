import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import GroupQueuePage from './GroupQueuePage'

const f = vi.hoisted(() => ({
  getGroup: vi.fn(),
  listGroupQueue: vi.fn(),
  openGroupQueuePost: vi.fn(),
  claimGroupPost: vi.fn(),
  approveGroupPost: vi.fn(),
  rejectGroupPost: vi.fn(),
}))

vi.mock('../api', () => ({
  getGroup: f.getGroup,
  listGroupQueue: f.listGroupQueue,
  openGroupQueuePost: f.openGroupQueuePost,
  claimGroupPost: f.claimGroupPost,
  approveGroupPost: f.approveGroupPost,
  rejectGroupPost: f.rejectGroupPost,
}))

afterEach(() => {
  cleanup()
})

beforeEach(() => {
  f.getGroup.mockReset()
  f.listGroupQueue.mockReset()
  f.openGroupQueuePost.mockReset()
  f.claimGroupPost.mockReset()
  f.approveGroupPost.mockReset()
  f.rejectGroupPost.mockReset()
})

function renderQueue() {
  return render(
    <MemoryRouter initialEntries={['/g/5/queue']}>
      <Routes>
        <Route path="/g/:id/queue" element={<GroupQueuePage />} />
      </Routes>
    </MemoryRouter>,
  )
}

it('never calls open on GET /queue, fires open explicitly, claims, validates reject reason, and reloads on 409', async () => {
  f.getGroup.mockResolvedValue({
    id: 5,
    name: 'Ôn thi Toán',
    description: null,
    privacy: 'PUBLIC',
    modState: 'NORMAL',
    isPreApprovalOn: true,
    isAnonymousOn: true,
    viewerRole: 'GROUP_MOD',
    posts: [],
    nextCursor: null,
    allowedActions: ['MANAGE_QUEUE'],
  })
  f.listGroupQueue
    .mockResolvedValueOnce({
      items: [
        {
          postId: 71,
          title: 'Cùng giải phương trình bậc hai',
          content: 'Mình chia sẻ cách tính biệt thức.',
          isAnonymous: true,
          publishState: 'PENDING',
          holder: null,
          reviewVersion: 2,
          holdVersion: 1,
          canDecide: true,
          createdAt: '2026-11-10T09:40:00Z',
        },
        {
          postId: 72,
          title: 'Bài của chính mình',
          content: 'Nội dung tự đăng',
          isAnonymous: false,
          publishState: 'PENDING',
          holder: null,
          reviewVersion: 2,
          holdVersion: 1,
          canDecide: false,
          createdAt: '2026-11-10T09:45:00Z',
        },
      ],
      nextCursor: null,
    })
    .mockResolvedValueOnce({ items: [], nextCursor: null })

  f.openGroupQueuePost.mockResolvedValue({
    postId: 71,
    title: 'Cùng giải phương trình bậc hai',
    content: 'Mình chia sẻ cách tính biệt thức.',
    isAnonymous: true,
    publishState: 'PENDING',
    holder: null,
    reviewVersion: 2,
    holdVersion: 1,
    canDecide: true,
    createdAt: '2026-11-10T09:40:00Z',
  })
  f.claimGroupPost.mockResolvedValue({
    postId: 71,
    publishState: 'PENDING',
    holder: {
      memberId: 9,
      displayName: 'Bình',
      lastActionAt: '2026-11-10T10:00:00Z',
      expiresAt: '2026-11-10T10:30:00Z',
    },
    reviewVersion: 2,
    holdVersion: 2,
  })
  f.rejectGroupPost.mockRejectedValueOnce(new ApiError(409, 'Phiên duyệt đã thay đổi', null))

  renderQueue()

  expect(await screen.findByText('Cùng giải phương trình bậc hai')).toBeTruthy()
  expect(f.openGroupQueuePost).not.toHaveBeenCalled()
  // Own post has canDecide: false -> no Nhận button for it
  expect(screen.getAllByRole('button', { name: 'Nhận' })).toHaveLength(1)

  fireEvent.click(screen.getByRole('button', { name: 'Mở chi tiết' }))
  await waitFor(() => expect(f.openGroupQueuePost).toHaveBeenCalledWith(5, 71, { reviewVersion: 2 }))

  fireEvent.click(screen.getByRole('button', { name: 'Nhận' }))
  await waitFor(() => expect(f.claimGroupPost).toHaveBeenCalledWith(5, 71, { reviewVersion: 2 }))
  expect(await screen.findByText(/Đang giữ: Bình/)).toBeTruthy()

  // Reject requires non-blank reason
  fireEvent.click(screen.getByRole('button', { name: 'Từ chối' }))
  expect(f.rejectGroupPost).not.toHaveBeenCalled()
  expect(screen.getByText('Vui lòng nhập lý do từ chối')).toBeTruthy()

  const reasonInput = screen.getByLabelText('Lý do từ chối') as HTMLTextAreaElement
  fireEvent.change(reasonInput, { target: { value: 'Chưa đúng chủ đề nhóm' } })
  fireEvent.click(screen.getByRole('button', { name: 'Từ chối' }))

  await waitFor(() =>
    expect(f.rejectGroupPost).toHaveBeenCalledWith(5, 71, {
      reviewVersion: 2,
      holdVersion: 2,
      reason: 'Chưa đúng chủ đề nhóm',
    }),
  )
  await waitFor(() => expect(f.listGroupQueue).toHaveBeenCalledTimes(2))
})

it('approves held post with reviewVersion and holdVersion and renders empty state', async () => {
  f.getGroup.mockResolvedValue({
    id: 5,
    name: 'Ôn thi Toán',
    description: null,
    privacy: 'PUBLIC',
    modState: 'NORMAL',
    isPreApprovalOn: true,
    isAnonymousOn: true,
    viewerRole: 'OWNER',
    posts: [],
    nextCursor: null,
    allowedActions: ['MANAGE_QUEUE'],
  })
  f.listGroupQueue.mockResolvedValueOnce({
    items: [
      {
        postId: 80,
        title: 'Bài đang giữ',
        content: 'Nội dung',
        isAnonymous: false,
        publishState: 'PENDING',
        holder: {
          memberId: 1,
          displayName: 'An',
          lastActionAt: '2026-11-10T10:00:00Z',
          expiresAt: '2026-11-10T10:30:00Z',
        },
        reviewVersion: 3,
        holdVersion: 4,
        canDecide: true,
        createdAt: '2026-11-10T09:50:00Z',
      },
    ],
    nextCursor: null,
  })
  f.approveGroupPost.mockResolvedValue({
    postId: 80,
    publishState: 'PUBLISHED',
    holder: null,
    reviewVersion: 3,
    holdVersion: 5,
  })

  renderQueue()
  fireEvent.click(await screen.findByRole('button', { name: 'Chấp nhận' }))
  await waitFor(() =>
    expect(f.approveGroupPost).toHaveBeenCalledWith(5, 80, { reviewVersion: 3, holdVersion: 4 }),
  )
  await waitFor(() => expect(screen.getByText('Không có bài nào chờ duyệt')).toBeTruthy())
})

import { cleanup, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import PostReviewPage from './PostReviewPage'

const f = vi.hoisted(() => ({
  getPostReview: vi.fn(),
  generation: 1,
  session: {
    epoch: 'one',
    status: 'ready',
    user: { id: 10, username: 'member', displayName: 'Member' },
    access: { destination: 'APP' },
  },
}))

vi.mock('../api', () => ({
  getPostReview: f.getPostReview,
}))

vi.mock('@/shared/auth', () => ({ useSession: () => f.session, hasRole: () => false }))
vi.mock('@/shared/authCoordinator', () => ({
  authCoordinator: {
    getSession: () => f.session,
    captureGeneration: () => f.generation,
  },
}))

beforeEach(() => {
  f.generation = 1
  f.session.epoch = 'one'
  f.getPostReview.mockReset()
})

afterEach(() => {
  cleanup()
})

function renderReview(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/p/:id/review" element={<PostReviewPage />} />
      </Routes>
    </MemoryRouter>,
  )
}

it('renders read-only post review without action bar or comment section', async () => {
  f.getPostReview.mockResolvedValue({
    id: 12,
    title: 'Bài viết bị ẩn để đối chiếu',
    content: '{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Nội dung lưu trữ"}]}]}',
    gradeLevel: 'GRADE_10',
    isAnonymous: false,
    groupId: null,
    publishState: 'PUBLISHED',
    modState: 'HIDDEN',
    lockLevel: 'NONE',
    isPermanentlyDeleted: true,
    readOnly: true,
    author: { id: 10, username: 'member', displayName: 'Member', avatarUrl: null, anonymous: false },
    attachments: [],
    topics: [{ id: 1, name: 'Toán học', slug: 'toan-hoc' }],
    tags: [],
    poll: null,
    createdAt: '2026-12-09T10:00:00Z',
    updatedAt: '2026-12-09T11:00:00Z',
    publishedAt: '2026-12-09T10:00:00Z',
  })

  renderReview('/p/12/review?contextType=APPEAL&contextId=99')

  expect(await screen.findByRole('heading', { name: 'Bài viết bị ẩn để đối chiếu' })).toBeTruthy()
  expect(screen.getByText('Nội dung lưu trữ')).toBeTruthy()
  expect(screen.getByText('Đã xóa vĩnh viễn')).toBeTruthy()
  expect(screen.queryByRole('group', { name: 'Thao tác với bài viết' })).toBeNull()
  expect(screen.queryByRole('heading', { name: /Bình luận/i })).toBeNull()
  expect(f.getPostReview).toHaveBeenCalledWith(12, 'APPEAL', 99, expect.any(AbortSignal))
})

it('shows forbidden state when context query params are missing', () => {
  renderReview('/p/12/review')
  expect(f.getPostReview).not.toHaveBeenCalled()
  expect(screen.getByText('Bạn không xem được trang này')).toBeTruthy()
})

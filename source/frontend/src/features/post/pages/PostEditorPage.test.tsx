import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import PostEditorPage from './PostEditorPage'

const f = vi.hoisted(() => ({
  createDraft: vi.fn(),
  updatePost: vi.fn(),
  submitPost: vi.fn(),
  uploadTemp: vi.fn(),
  generation: 1,
  session: {
    epoch: 'one',
    status: 'ready',
    user: { id: 10, username: 'member', displayName: 'Member' },
    access: { destination: 'APP' },
  },
}))

vi.mock('../api', () => ({
  createPostDraft: f.createDraft,
  updatePost: f.updatePost,
  submitPost: f.submitPost,
  uploadTempAttachment: f.uploadTemp,
}))

vi.mock('@/features/group/api', () => ({
  getGroup: () => Promise.resolve({
    id: 7,
    name: 'Nhóm 7',
    isAnonymousOn: true,
  }),
}))

vi.mock('@/shared/auth', () => ({ useSession: () => f.session }))
vi.mock('@/shared/authCoordinator', () => ({
  authCoordinator: {
    getSession: () => f.session,
    captureGeneration: () => f.generation,
  },
}))

beforeEach(() => {
  f.generation = 1
  f.session.epoch = 'one'
  f.createDraft.mockResolvedValue({
    id: 42,
    title: 'Bài nháp',
    content: null,
    gradeLevel: null,
    isAnonymous: false,
    groupId: null,
    publishState: 'DRAFT',
    modState: 'NORMAL',
    lockLevel: 'NONE',
    textVersion: 1,
    scanVersion: 1,
    isEditedWhileHidden: false,
    attachments: [],
    updatedAt: '2026-12-11T12:00:00Z',
  })
  f.updatePost.mockResolvedValue({
    id: 5,
    title: 'Đã sửa',
    content: null,
    gradeLevel: 'GRADE_11',
    isAnonymous: false,
    groupId: null,
    publishState: 'PUBLISHED',
    modState: 'NORMAL',
    lockLevel: 'NONE',
    textVersion: 2,
    scanVersion: 2,
    isEditedWhileHidden: false,
    attachments: [],
    updatedAt: '2026-12-11T12:05:00Z',
  })
})

afterEach(() => {
  cleanup()
  vi.resetAllMocks()
})

function renderAt(initialEntry: string) {
  return render(
    <MemoryRouter initialEntries={[initialEntry]}>
      <Routes>
        <Route path="/write" element={<PostEditorPage />} />
        <Route path="/p/:id/edit" element={<PostEditorPage />} />
        <Route path="/p/:id" element={<div>post-detail</div>} />
      </Routes>
    </MemoryRouter>,
  )
}

it('hides anonymous control outside group and saves a non-group draft', async () => {
  renderAt('/write')
  expect(screen.queryByRole('switch', { name: /Đăng ẩn danh/i })).toBeNull()

  fireEvent.change(screen.getByLabelText('Tiêu đề'), { target: { value: 'Bài nháp' } })
  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Lưu nháp' }))
  })

  expect(f.createDraft).toHaveBeenCalledTimes(1)
  expect(f.createDraft).toHaveBeenCalledWith(
    expect.objectContaining({
      title: 'Bài nháp',
      isAnonymous: false,
      groupId: null,
    }),
  )
})

it('shows field validation errors from ApiError data.errors', async () => {
  f.createDraft.mockRejectedValue(
    new ApiError(400, 'Dữ liệu không hợp lệ', {
      errors: [{ field: 'title', message: 'Tiêu đề tối đa 150 ký tự' }],
    }),
  )

  renderAt('/write')
  fireEvent.change(screen.getByLabelText('Tiêu đề'), { target: { value: 'a'.repeat(151) } })
  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Lưu nháp' }))
  })

  expect(await screen.findByText('Tiêu đề tối đa 150 ký tự')).toBeTruthy()
})

it('shows anonymous toggle when group query param is present and updates on edit route', async () => {
  renderAt('/p/5/edit?group=7')
  expect(await screen.findByRole('switch', { name: /Đăng ẩn danh/i })).toBeTruthy()

  fireEvent.change(screen.getByLabelText('Tiêu đề'), { target: { value: 'Đã sửa' } })
  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))
  })

  expect(f.updatePost).toHaveBeenCalledWith(
    5,
    expect.objectContaining({
      title: 'Đã sửa',
    }),
  )
})

it('submits a new post and navigates to detail view', async () => {
  f.submitPost.mockResolvedValue({
    id: 42,
    publishState: 'PUBLISHED',
    outcome: 'PUBLISHED',
    isInReviewQueue: false,
    isAwaitingGroupReview: false,
    publishedAt: '2026-12-12T00:00:00Z',
  })
  renderAt('/write')

  fireEvent.change(screen.getByLabelText('Tiêu đề'), { target: { value: 'Bài gửi duyệt' } })
  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Đăng bài' }))
  })

  expect(f.createDraft).toHaveBeenCalled()
  expect(f.submitPost).toHaveBeenCalledWith(42)
  expect(await screen.findByText('post-detail')).toBeTruthy()
})

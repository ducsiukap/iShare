import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import PostEditorPage from './PostEditorPage'

const f = vi.hoisted(() => ({
  createDraft: vi.fn(),
  updatePost: vi.fn(),
  getDetail: vi.fn(),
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
  getPostDetail: f.getDetail,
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
  f.getDetail.mockResolvedValue({
    id: 5,
    title: 'Bài đã lưu',
    content: '{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Nội dung đã lưu"}]}]}',
    gradeLevel: 'GRADE_11',
    isAnonymous: true,
    groupId: 7,
    isAuthor: true,
    publishState: 'PUBLISHED',
    lockLevel: 'NONE',
    attachments: [{ id: 17, kind: 'DOCUMENT', fileFormat: 'DOCX', fileSize: 1024, fileName: 'Mẫu bìa.docx', fileUrl: 'https://example.test/file.docx' }],
    poll: { options: [{ id: 1, label: 'Lựa chọn đã lưu' }] },
  })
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

  expect(screen.getByText('Đã lưu thay đổi.')).toBeTruthy()
  expect(screen.getByRole('link', { name: 'Mở bản nháp đã lưu' }).getAttribute('href')).toBe('/p/42/edit')
  expect((screen.getByLabelText('Tiêu đề') as HTMLInputElement).value).toBe('Bài nháp')
  expect(f.getDetail).not.toHaveBeenCalled()

  f.updatePost.mockResolvedValue({ id: 42, publishState: 'DRAFT', attachments: [] })
  f.submitPost.mockResolvedValue({ id: 42, publishState: 'PENDING', outcome: 'PENDING_SCAN' })
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Đăng bài' })) })
  expect(f.createDraft).toHaveBeenCalledTimes(1)
  expect(f.updatePost).toHaveBeenCalledWith(42, expect.objectContaining({ title: 'Bài nháp' }))
  expect(f.submitPost).toHaveBeenCalledWith(42)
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

it('loads saved content and group metadata from the post on the edit route', async () => {
  renderAt('/p/5/edit')
  expect(await screen.findByRole('switch', { name: /Đăng ẩn danh/i })).toBeTruthy()
  expect(f.getDetail).toHaveBeenCalledWith(5, expect.any(AbortSignal))
  expect((screen.getByLabelText('Tiêu đề') as HTMLInputElement).value).toBe('Bài đã lưu')
  expect(screen.getByRole('textbox', { name: 'Nội dung bài viết' }).textContent).toBe('Nội dung đã lưu')
  expect(screen.getByText('Mẫu bìa.docx')).toBeTruthy()
  expect(screen.getByText('Lựa chọn đã lưu')).toBeTruthy()
  expect(screen.queryByRole('button', { name: 'Đăng bài' })).toBeNull()

  fireEvent.change(screen.getByLabelText('Tiêu đề'), { target: { value: 'Đã sửa' } })
  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))
  })

  expect(f.updatePost).toHaveBeenCalledWith(
    5,
    expect.objectContaining({
      title: 'Đã sửa',
      content: expect.stringContaining('Nội dung đã lưu'),
      gradeLevel: 'GRADE_11',
      isAnonymous: true,
      attachmentTempIds: [],
      poll: null,
    }),
  )
})

it('keeps the edit form unavailable until the requested post has loaded', async () => {
  let finish!: (value: { id: number; isAuthor: boolean }) => void
  f.getDetail.mockImplementation(() => new Promise((resolve) => { finish = resolve }))
  renderAt('/p/5/edit')
  expect(screen.queryByRole('button', { name: 'Lưu thay đổi' })).toBeNull()
  expect(screen.getByRole('status').textContent).toContain('Đang tải bài viết')
  await act(async () => { finish({ id: 5, isAuthor: false }) })
  expect(screen.queryByRole('button', { name: 'Lưu thay đổi' })).toBeNull()
  expect(f.updatePost).not.toHaveBeenCalled()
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

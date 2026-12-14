import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import PostDetailPage from './PostDetailPage'

const f = vi.hoisted(() => ({
  getDetail: vi.fn(),
  getComments: vi.fn(),
  setPostUpvote: vi.fn(),
  requestPostSummary: vi.fn(),
  submitContentReport: vi.fn(),
  generation: 1,
  session: {
    epoch: 'one',
    status: 'ready',
    user: { id: 10, username: 'member', displayName: 'Member' },
    access: { destination: 'APP' },
  },
}))

vi.mock('../api', () => ({
  getPostDetail: f.getDetail,
  setPostUpvote: f.setPostUpvote,
  requestPostSummary: f.requestPostSummary,
  submitContentReport: f.submitContentReport,
  getComments: f.getComments,
  createComment: vi.fn(),
  editComment: vi.fn(),
  deleteComment: vi.fn(),
}))

vi.mock('@/shared/auth', () => ({ useSession: () => f.session, hasRole: () => false }))
vi.mock('@/shared/authCoordinator', () => ({
  authCoordinator: {
    getSession: () => f.session,
    captureGeneration: () => f.generation,
  },
}))

const BASE_POST = {
  id: 12,
  title: 'Bài viết Toán 10',
  content:
    '{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Nội dung chi tiết"}]}]}',
  gradeLevel: 'GRADE_10',
  isAnonymous: false,
  groupId: null,
  publishState: 'PUBLISHED',
  modState: 'NORMAL',
  lockLevel: 'NONE',
  isAuthor: false,
  hasRevisions: true,
  wordCount: 350,
  textVersion: 1,
  author: {
    id: 5,
    username: 'teacher',
    displayName: 'Thầy Giáo',
    avatarUrl: null,
    anonymous: false,
  },
  attachments: [
    {
      id: 1,
      kind: 'DOCUMENT',
      fileFormat: 'PDF',
      fileSize: 2048,
      fileUrl: 'https://cdn.example.test/de-thi.pdf',
      fileName: 'de-thi.pdf',
    },
  ],
  topics: [{ id: 1, name: 'Đại số' }],
  tags: [{ id: 1, name: 'ôn_thi' }],
  poll: {
    id: 3,
    allowMultiple: false,
    showResultBeforeVote: false,
    expiresAt: '2026-12-10T00:00:00Z',
    closed: true,
    options: [
      { id: 101, label: 'Phương án A' },
      { id: 102, label: 'Phương án B' },
    ],
    ownOptionIds: [],
    canViewResults: true,
    results: [
      { optionId: 101, count: 3, percentage: 75 },
      { optionId: 102, count: 1, percentage: 25 },
    ],
    totalSelections: 4,
  },
  createdAt: '2026-12-09T10:00:00Z',
  updatedAt: '2026-12-09T11:00:00Z',
  publishedAt: '2026-12-09T10:00:00Z',
  upvotes: 5,
  upvoted: false,
  commentCount: 2,
}

beforeEach(() => {
  f.generation = 1
  f.session.epoch = 'one'
  f.getDetail.mockResolvedValue(BASE_POST)
  f.getComments.mockResolvedValue({ items: [], nextCursor: null })
})

afterEach(() => {
  cleanup()
  vi.resetAllMocks()
})

function renderDetail(path = '/p/12') {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/p/:id" element={<PostDetailPage />} />
      </Routes>
    </MemoryRouter>,
  )
}

it('renders post body, attachments, taxonomy, history link and closed poll results', async () => {
  renderDetail('/p/12')

  expect(await screen.findByRole('heading', { name: 'Bài viết Toán 10' })).toBeTruthy()
  expect(screen.getByText('de-thi.pdf')).toBeTruthy()
  expect(screen.getByRole('link', { name: 'Đại số' }).getAttribute('href')).toBe('/search?topic=1')
  expect(screen.getByRole('link', { name: '#ôn_thi' }).getAttribute('href')).toBe('/search?tag=%C3%B4n_thi')
  const historyLink = screen.getByRole('link', { name: 'Xem lịch sử' })
  expect(historyLink.getAttribute('href')).toBe('/p/12/history')
  expect(screen.getByText(/75%/)).toBeTruthy()
})

it('renders 404 unavailable state when backend returns 404', async () => {
  f.getDetail.mockRejectedValue(new ApiError(404, 'Không tìm thấy bài viết', null))
  renderDetail('/p/999')

  expect(await screen.findByText('Nội dung không tồn tại')).toBeTruthy()
})

it('discards stale response from previous epoch', async () => {
  let resolve!: (value: unknown) => void
  f.getDetail.mockReturnValue(new Promise((r) => { resolve = r }))

  renderDetail('/p/12')
  f.session.epoch = 'two'
  f.generation++

  await act(async () => {
    resolve(BASE_POST)
  })

  expect(screen.queryByRole('heading', { name: 'Bài viết Toán 10' })).toBeNull()
})

it('toggles post upvote via ActionBar', async () => {
  f.setPostUpvote
    .mockResolvedValueOnce({
      target: 'POST:12',
      active: true,
      count: 6,
      effectiveAt: '2026-12-12T04:00:00Z',
    })
    .mockResolvedValueOnce({
      target: 'POST:12',
      active: false,
      count: 5,
      effectiveAt: '2026-12-12T04:00:05Z',
    })

  renderDetail('/p/12')
  expect(await screen.findByRole('heading', { name: 'Bài viết Toán 10' })).toBeTruthy()

  const upvoteButton = screen.getByRole('button', { name: /Upvote.*5/ })
  await act(async () => {
    fireEvent.click(upvoteButton)
  })
  expect(f.setPostUpvote).toHaveBeenCalledWith(12, true)
  expect(screen.getByRole('button', { name: /Upvote.*6/ })).toBeTruthy()

  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: /Upvote.*6/ }))
  })
  expect(f.setPostUpvote).toHaveBeenCalledWith(12, false)
  expect(screen.getByRole('button', { name: /Upvote.*5/ })).toBeTruthy()
})

it('opens AI summary drawer when Tóm tắt is clicked', async () => {
  f.requestPostSummary.mockResolvedValue({
    postId: 12,
    summary: 'Tóm tắt nhanh bài viết Toán 10.',
    createdAt: '2026-12-12T04:00:00Z',
    expiresAt: '2026-12-13T04:00:00Z',
    textVersion: 1,
    disclaimer: 'Tóm tắt chưa bao gồm nội dung tệp đính kèm',
  })

  renderDetail('/p/12')
  expect(await screen.findByRole('heading', { name: 'Bài viết Toán 10' })).toBeTruthy()

  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Tóm tắt' }))
  })

  expect(await screen.findByText('Tóm tắt nhanh bài viết Toán 10.')).toBeTruthy()
  expect(screen.getByText('Tóm tắt chưa bao gồm nội dung tệp đính kèm')).toBeTruthy()
})

it('opens report dialog and submits post report', async () => {
  f.submitContentReport.mockResolvedValue({
    reportId: 101,
    targetType: 'POST',
    targetId: 12,
    createdAt: '2026-12-13T12:00:00Z',
  })

  renderDetail('/p/12')
  expect(await screen.findByRole('heading', { name: 'Bài viết Toán 10' })).toBeTruthy()

  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Báo cáo' }))
  })
  expect(await screen.findByRole('dialog')).toBeTruthy()

  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Gửi báo cáo' }))
  })

  expect(f.submitContentReport).toHaveBeenCalledWith('POST', 12, 'SPAM', null, [])
})

import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import PostHistoryPage from './PostHistoryPage'

const f = vi.hoisted(() => ({
  getRevisions: vi.fn(),
  generation: 1,
  session: {
    epoch: 'one',
    status: 'ready',
    user: { id: 10, username: 'member', displayName: 'Member' },
    access: { destination: 'APP' },
  },
}))

vi.mock('../api', () => ({
  getPostRevisions: f.getRevisions,
}))

vi.mock('@/shared/auth', () => ({ useSession: () => f.session }))
vi.mock('@/shared/authCoordinator', () => ({
  authCoordinator: {
    getSession: () => f.session,
    captureGeneration: () => f.generation,
  },
}))

const REV_2 = {
  id: 2,
  title: 'Phiên bản 2',
  content:
    '{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Nội dung 2"}]}]}',
  editedAt: '2026-12-10T12:00:00Z',
  editor: {
    id: 5,
    username: 'teacher',
    displayName: 'Thầy Giáo',
    avatarUrl: null,
    anonymous: false,
  },
}

const REV_1 = {
  id: 1,
  title: 'Phiên bản 1',
  content:
    '{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Nội dung 1"}]}]}',
  editedAt: '2026-12-09T12:00:00Z',
  editor: {
    id: 5,
    username: 'teacher',
    displayName: 'Thầy Giáo',
    avatarUrl: null,
    anonymous: false,
  },
}

beforeEach(() => {
  f.generation = 1
  f.session.epoch = 'one'
  f.getRevisions.mockReset()
})

afterEach(() => {
  cleanup()
  vi.resetAllMocks()
})

function renderHistory(path = '/p/12/history') {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/p/:id/history" element={<PostHistoryPage />} />
      </Routes>
    </MemoryRouter>,
  )
}

it('renders revisions and deduplicates by revision id on load more', async () => {
  f.getRevisions
    .mockResolvedValueOnce({ items: [REV_2], nextCursor: 'cursor-1' })
    .mockResolvedValueOnce({ items: [REV_2, REV_1], nextCursor: null })

  renderHistory('/p/12/history')

  expect(await screen.findByRole('heading', { name: 'Phiên bản 2' })).toBeTruthy()
  const loadMoreBtn = screen.getByRole('button', { name: 'Xem thêm' })
  await act(async () => {
    fireEvent.click(loadMoreBtn)
  })

  expect(await screen.findByRole('heading', { name: 'Phiên bản 1' })).toBeTruthy()
  expect(screen.getAllByRole('heading', { name: 'Phiên bản 2' })).toHaveLength(1)
})

it('shows unavailable 404 state when post is unreadable', async () => {
  f.getRevisions.mockRejectedValue(new ApiError(404, 'Không tìm thấy bài viết', null))
  renderHistory('/p/999/history')

  expect(await screen.findByText('Nội dung không tồn tại')).toBeTruthy()
})

it('discards stale response from previous epoch', async () => {
  let resolve!: (value: unknown) => void
  f.getRevisions.mockReturnValue(new Promise((r) => { resolve = r }))

  renderHistory('/p/12/history')
  f.session.epoch = 'two'
  f.generation++

  await act(async () => {
    resolve({ items: [REV_2], nextCursor: null })
  })

  expect(screen.queryByRole('heading', { name: 'Phiên bản 2' })).toBeNull()
})

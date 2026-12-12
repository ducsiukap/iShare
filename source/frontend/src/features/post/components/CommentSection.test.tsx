import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { CommentSection } from './CommentSection'

const f = vi.hoisted(() => ({
  getComments: vi.fn(),
  createComment: vi.fn(),
  editComment: vi.fn(),
  deleteComment: vi.fn(),
  setCommentUpvote: vi.fn(),
  generation: 1,
  session: {
    epoch: 'one',
    status: 'ready',
    user: { id: 10, username: 'member', displayName: 'Member', avatarUrl: null },
    access: { destination: 'APP' },
  } as {
    epoch: string
    status: string
    user: { id: number; username: string; displayName: string; avatarUrl: string | null } | null
    access: { destination: string }
  },
}))

vi.mock('../api', () => ({
  getComments: f.getComments,
  createComment: f.createComment,
  editComment: f.editComment,
  deleteComment: f.deleteComment,
  setCommentUpvote: f.setCommentUpvote,
}))

vi.mock('@/shared/auth', () => ({ useSession: () => f.session }))
vi.mock('@/shared/authCoordinator', () => ({
  authCoordinator: {
    getSession: () => f.session,
    captureGeneration: () => f.generation,
  },
}))

const doc = (text: string) =>
  JSON.stringify({
    version: 1,
    type: 'doc',
    content: [{ type: 'paragraph', content: [{ type: 'text', text }] }],
  })

const ROOT_COMMENT = {
  id: 100,
  postId: 12,
  parentCommentId: null,
  repliedToId: null,
  repliedToAuthorName: null,
  content: doc('Bình luận gốc'),
  deleted: false,
  removed: false,
  own: true,
  isPostAuthor: false,
  edited: false,
  author: { id: 10, username: 'member', displayName: 'Member', avatarUrl: null, anonymous: false },
  upvotes: 3,
  upvoted: false,
  publishedAt: '2026-12-12T00:00:00Z',
  editedAt: null,
  replies: [
    {
      id: 101,
      postId: 12,
      parentCommentId: 100,
      repliedToId: 100,
      repliedToAuthorName: 'Member',
      content: doc('Trả lời cấp 2'),
      deleted: false,
      removed: false,
      own: false,
      isPostAuthor: true,
      edited: false,
      author: { id: 5, username: 'teacher', displayName: 'Thầy Giáo', avatarUrl: null, anonymous: false },
      upvotes: 1,
      upvoted: false,
      publishedAt: '2026-12-12T00:01:00Z',
      editedAt: null,
      replies: [],
    },
  ],
}

beforeEach(() => {
  f.session = {
    epoch: 'one',
    status: 'ready',
    user: { id: 10, username: 'member', displayName: 'Member', avatarUrl: null },
    access: { destination: 'APP' },
  }
  f.getComments.mockReset()
  f.createComment.mockReset()
  f.editComment.mockReset()
  f.deleteComment.mockReset()
  f.setCommentUpvote.mockReset()
})

afterEach(() => {
  cleanup()
})

it('renders 2-level comments, switches sort, and loads more', async () => {
  f.getComments
    .mockResolvedValueOnce({ items: [ROOT_COMMENT], nextCursor: 'next-1' })
    .mockResolvedValueOnce({
      items: [{ ...ROOT_COMMENT, id: 102, content: doc('Trang hai'), replies: [] }],
      nextCursor: null,
    })
    .mockResolvedValueOnce({
      items: [{ ...ROOT_COMMENT, id: 103, content: doc('Sắp xếp mới nhất'), replies: [] }],
      nextCursor: null,
    })

  render(
    <MemoryRouter>
      <CommentSection postId={12} lockLevel="NONE" />
    </MemoryRouter>,
  )

  expect(await screen.findByText('Bình luận gốc')).toBeTruthy()
  expect(screen.getByText('Trả lời cấp 2')).toBeTruthy()

  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Xem thêm bình luận' }))
  })
  expect(await screen.findByText('Trang hai')).toBeTruthy()

  await act(async () => {
    fireEvent.click(screen.getByRole('radio', { name: 'Mới nhất' }))
  })
  expect(f.getComments).toHaveBeenLastCalledWith(12, 'NEWEST', null, 20, expect.any(AbortSignal))
  expect(await screen.findByText('Sắp xếp mới nhất')).toBeTruthy()
})

it('shows guest login prompt when unauthenticated', async () => {
  f.session = {
    epoch: 'guest',
    status: 'ready',
    user: null,
    access: { destination: 'APP' },
  }
  f.getComments.mockResolvedValue({ items: [], nextCursor: null })

  render(
    <MemoryRouter>
      <CommentSection postId={12} lockLevel="NONE" />
    </MemoryRouter>,
  )

  expect(await screen.findByText('Đăng nhập để tham gia bình luận')).toBeTruthy()
  expect(screen.getByRole('button', { name: 'Đăng nhập' })).toBeTruthy()
})

it('shows locked hint and allows author soft-delete keeping live replies', async () => {
  f.getComments.mockResolvedValue({ items: [ROOT_COMMENT], nextCursor: null })
  f.deleteComment.mockResolvedValue({
    ...ROOT_COMMENT,
    content: null,
    deleted: true,
    replies: [],
  })

  render(
    <MemoryRouter>
      <CommentSection postId={12} lockLevel="COMMENT_LOCKED" />
    </MemoryRouter>,
  )

  expect(await screen.findByText('Bài viết đã bị khóa bình luận')).toBeTruthy()
  expect(screen.getByText('Bình luận gốc')).toBeTruthy()

  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Thao tác bình luận' }))
  })
  expect(screen.queryByRole('menuitem', { name: 'Chỉnh sửa' })).toBeNull()

  await act(async () => {
    fireEvent.click(screen.getByRole('menuitem', { name: 'Xóa' }))
  })

  expect(f.deleteComment).toHaveBeenCalledWith(100)
  expect(await screen.findByText('[Bình luận đã bị xóa]')).toBeTruthy()
  expect(screen.getByText('Trả lời cấp 2')).toBeTruthy()
})

it('toggles upvote on another author comment', async () => {
  f.getComments.mockResolvedValue({ items: [ROOT_COMMENT], nextCursor: null })
  f.setCommentUpvote.mockResolvedValue({
    target: 'COMMENT:101',
    active: true,
    count: 2,
    effectiveAt: '2026-12-12T04:00:00Z',
  })

  render(
    <MemoryRouter>
      <CommentSection postId={12} lockLevel="NONE" />
    </MemoryRouter>,
  )

  expect(await screen.findByText('Trả lời cấp 2')).toBeTruthy()
  const replyUpvote = screen.getByRole('button', { name: /Upvote.*1/ })
  await act(async () => {
    fireEvent.click(replyUpvote)
  })

  expect(f.setCommentUpvote).toHaveBeenCalledWith(101, true)
  expect(replyUpvote.getAttribute('aria-pressed')).toBe('true')
  expect(replyUpvote.textContent).toContain('2')
})

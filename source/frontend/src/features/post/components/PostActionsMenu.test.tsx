import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import { PostActionsMenu } from './PostActionsMenu'

const f = vi.hoisted(() => ({
  setPostLock: vi.fn(),
  softDeletePost: vi.fn(),
  restorePost: vi.fn(),
  setPostSelfVisibility: vi.fn(),
  getPostMute: vi.fn(),
  mutePost: vi.fn(),
  unmutePost: vi.fn(),
  generation: 1,
  session: {
    epoch: 'one',
    status: 'ready',
    user: { id: 10, username: 'member', displayName: 'Member', role: 'USER' as 'USER' | 'MODERATOR' | 'ADMIN' },
    access: { destination: 'APP' },
  },
}))

vi.mock('../api', () => ({
  setPostLock: f.setPostLock,
  softDeletePost: f.softDeletePost,
  restorePost: f.restorePost,
  setPostSelfVisibility: f.setPostSelfVisibility,
}))

vi.mock('@/features/notification/api', () => ({
  getPostMute: f.getPostMute,
  mutePost: f.mutePost,
  unmutePost: f.unmutePost,
}))

vi.mock('@/shared/auth', () => ({
  useSession: () => f.session,
  hasRole: (role: string | undefined, required: string) => {
    const rank: Record<string, number> = { USER: 0, MODERATOR: 1, ADMIN: 2 }
    return role ? (rank[role] ?? 0) >= (rank[required] ?? 0) : false
  },
}))

vi.mock('@/shared/authCoordinator', () => ({
  authCoordinator: {
    getSession: () => f.session,
    captureGeneration: () => f.generation,
  },
}))

beforeEach(() => {
  f.generation = 1
  f.session.epoch = 'one'
  f.session.user.role = 'USER'
  f.setPostLock.mockReset()
  f.softDeletePost.mockReset()
  f.restorePost.mockReset()
  f.setPostSelfVisibility.mockReset()
  f.getPostMute.mockReset()
  f.getPostMute.mockResolvedValue({ targetId: 12, muted: false })
  f.mutePost.mockReset()
  f.unmutePost.mockReset()
})

afterEach(() => {
  cleanup()
  vi.resetAllMocks()
})

it('shows post mute checkbox for non-author regular user', async () => {
  render(
    <MemoryRouter>
      <PostActionsMenu postId={12} lockLevel="NONE" isAuthor={false} />
    </MemoryRouter>,
  )
  const trigger = await screen.findByRole('button', { name: 'Mở thao tác bài viết' })
  fireEvent.click(trigger)
  expect(await screen.findByRole('menuitemcheckbox', { name: 'Tắt thông báo cho bài này' })).toBeTruthy()
  expect(screen.queryByRole('menuitem', { name: 'Sửa bài viết' })).toBeNull()
})

it('allows author to lock comments but hides FULLY_LOCKED', async () => {
  const onLockChange = vi.fn()
  f.setPostLock.mockResolvedValue({
    id: 12,
    lockLevel: 'COMMENT_LOCKED',
    lockedBy: 'AUTHOR',
    allowedActions: ['NONE', 'COMMENT_LOCKED'],
  })

  render(
    <MemoryRouter>
      <PostActionsMenu
        postId={12}
        lockLevel="NONE"
        isAuthor
        onLockChange={onLockChange}
      />
    </MemoryRouter>,
  )

  fireEvent.click(screen.getByRole('button', { name: 'Mở thao tác bài viết' }))
  expect(await screen.findByText('Khóa bình luận')).toBeTruthy()
  expect(screen.queryByText('Khóa toàn bộ')).toBeNull()

  await act(async () => {
    fireEvent.click(screen.getByText('Khóa bình luận'))
  })

  expect(f.setPostLock).toHaveBeenCalledWith(12, 'COMMENT_LOCKED')
  expect(onLockChange).toHaveBeenCalledWith(
    expect.objectContaining({ lockLevel: 'COMMENT_LOCKED' }),
  )
})

it('shows FULLY_LOCKED for moderator and displays error on failure', async () => {
  f.session.user.role = 'MODERATOR'
  f.setPostLock.mockRejectedValue(new ApiError(403, 'Không đủ quyền', null))

  render(
    <MemoryRouter>
      <PostActionsMenu postId={12} lockLevel="NONE" isAuthor={false} />
    </MemoryRouter>,
  )

  fireEvent.click(screen.getByRole('button', { name: 'Mở thao tác bài viết' }))
  const fullOpt = await screen.findByText('Khóa toàn bộ')
  await act(async () => {
    fireEvent.click(fullOpt)
  })

  expect(f.setPostLock).toHaveBeenCalledWith(12, 'FULLY_LOCKED')
  expect(await screen.findByText('Không đủ quyền')).toBeTruthy()
})

it('allows author to soft-delete and restore deleted post', async () => {
  const onLifecycleChange = vi.fn()
  f.softDeletePost.mockResolvedValue({
    id: 12,
    publishState: 'DELETED',
    restoreEndsAt: '2026-12-19T00:00:00Z',
    isPermanentlyDeleted: false,
  })
  f.restorePost.mockResolvedValue({
    id: 12,
    publishState: 'PUBLISHED',
    restoreEndsAt: null,
    isPermanentlyDeleted: false,
  })

  const { rerender } = render(
    <MemoryRouter>
      <PostActionsMenu
        postId={12}
        lockLevel="NONE"
        publishState="PUBLISHED"
        isAuthor
        onLifecycleChange={onLifecycleChange}
      />
    </MemoryRouter>,
  )

  fireEvent.click(screen.getByRole('button', { name: 'Mở thao tác bài viết' }))
  const delItem = await screen.findByText('Xóa bài viết')
  await act(async () => {
    fireEvent.click(delItem)
  })
  expect(f.softDeletePost).toHaveBeenCalledWith(12)
  expect(onLifecycleChange).toHaveBeenCalledWith(
    expect.objectContaining({ publishState: 'DELETED' }),
  )

  rerender(
    <MemoryRouter>
      <PostActionsMenu
        postId={12}
        lockLevel="NONE"
        publishState="DELETED"
        isAuthor
        onLifecycleChange={onLifecycleChange}
      />
    </MemoryRouter>,
  )

  fireEvent.click(screen.getByRole('button', { name: 'Mở thao tác bài viết' }))
  const restoreItem = await screen.findByText('Khôi phục bài viết')
  await act(async () => {
    fireEvent.click(restoreItem)
  })
  expect(f.restorePost).toHaveBeenCalledWith(12)
  expect(onLifecycleChange).toHaveBeenCalledWith(
    expect.objectContaining({ publishState: 'PUBLISHED' }),
  )
})

it('allows author to self-hide and unhide published post', async () => {
  const onVisibilityChange = vi.fn()
  f.setPostSelfVisibility
    .mockResolvedValueOnce({
      id: 12,
      publishState: 'HIDDEN',
      isEditedWhileHidden: false,
      rescanEnqueued: false,
    })
    .mockResolvedValueOnce({
      id: 12,
      publishState: 'PUBLISHED',
      isEditedWhileHidden: false,
      rescanEnqueued: true,
    })

  const { rerender } = render(
    <MemoryRouter>
      <PostActionsMenu
        postId={12}
        lockLevel="NONE"
        publishState="PUBLISHED"
        isAuthor
        onVisibilityChange={onVisibilityChange}
      />
    </MemoryRouter>,
  )

  fireEvent.click(screen.getByRole('button', { name: 'Mở thao tác bài viết' }))
  const hideItem = await screen.findByText('Ẩn bài viết')
  await act(async () => {
    fireEvent.click(hideItem)
  })
  expect(f.setPostSelfVisibility).toHaveBeenCalledWith(12, true)
  expect(onVisibilityChange).toHaveBeenCalledWith(
    expect.objectContaining({ publishState: 'HIDDEN' }),
  )

  rerender(
    <MemoryRouter>
      <PostActionsMenu
        postId={12}
        lockLevel="NONE"
        publishState="HIDDEN"
        isAuthor
        onVisibilityChange={onVisibilityChange}
      />
    </MemoryRouter>,
  )

  fireEvent.click(screen.getByRole('button', { name: 'Mở thao tác bài viết' }))
  const unhideItem = await screen.findByText('Hiện lại bài viết')
  await act(async () => {
    fireEvent.click(unhideItem)
  })
  expect(f.setPostSelfVisibility).toHaveBeenCalledWith(12, false)
  expect(onVisibilityChange).toHaveBeenCalledWith(
    expect.objectContaining({ publishState: 'PUBLISHED', rescanEnqueued: true }),
  )
})

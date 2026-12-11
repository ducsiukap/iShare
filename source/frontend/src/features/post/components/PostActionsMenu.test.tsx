import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import { PostActionsMenu } from './PostActionsMenu'

const f = vi.hoisted(() => ({
  setPostLock: vi.fn(),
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
})

afterEach(() => {
  cleanup()
  vi.resetAllMocks()
})

it('hides menu for non-author regular user', () => {
  const { container } = render(
    <MemoryRouter>
      <PostActionsMenu postId={12} lockLevel="NONE" isAuthor={false} />
    </MemoryRouter>,
  )
  expect(container.firstChild).toBeNull()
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

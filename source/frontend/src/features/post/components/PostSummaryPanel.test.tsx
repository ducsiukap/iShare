import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import { PostSummaryPanel } from './PostSummaryPanel'

const f = vi.hoisted(() => ({
  requestPostSummary: vi.fn(),
  generation: 1,
  session: {
    epoch: 'one',
    status: 'ready',
    user: { id: 10, username: 'member', displayName: 'Member' },
    access: { destination: 'APP' },
  } as {
    epoch: string
    status: string
    user: { id: number; username: string; displayName: string } | null
    access: { destination: string }
  },
}))

vi.mock('../api', () => ({
  requestPostSummary: f.requestPostSummary,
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
  f.session = {
    epoch: 'one',
    status: 'ready',
    user: { id: 10, username: 'member', displayName: 'Member' },
    access: { destination: 'APP' },
  }
  f.requestPostSummary.mockReset()
})

afterEach(() => {
  cleanup()
})

it('renders summary and disclaimer when drawer opens for authenticated user', async () => {
  f.requestPostSummary.mockResolvedValue({
    postId: 12,
    summary: 'Bài viết trình bày phương pháp giải phương trình bậc hai.',
    createdAt: '2026-12-12T04:00:00Z',
    expiresAt: '2026-12-13T04:00:00Z',
    textVersion: 1,
    disclaimer: 'Tóm tắt chưa bao gồm nội dung tệp đính kèm',
  })

  render(
    <MemoryRouter>
      <PostSummaryPanel open postId={12} textVersion={1} onClose={() => {}} />
    </MemoryRouter>,
  )

  expect(await screen.findByText('Bài viết trình bày phương pháp giải phương trình bậc hai.')).toBeTruthy()
  expect(screen.getByText('Tóm tắt chưa bao gồm nội dung tệp đính kèm')).toBeTruthy()
  expect(f.requestPostSummary).toHaveBeenCalledWith(12, expect.any(AbortSignal))
})

it('shows login and register prompts for guest without calling summary API', () => {
  f.session = {
    epoch: 'guest',
    status: 'ready',
    user: null,
    access: { destination: 'APP' },
  }

  render(
    <MemoryRouter>
      <PostSummaryPanel open postId={12} textVersion={1} onClose={() => {}} />
    </MemoryRouter>,
  )

  expect(screen.getByText('Đăng nhập để xem tóm tắt bài viết bằng AI.')).toBeTruthy()
  expect(screen.getByRole('button', { name: 'Đăng nhập' })).toBeTruthy()
  expect(screen.getByRole('button', { name: 'Đăng ký' })).toBeTruthy()
  expect(f.requestPostSummary).not.toHaveBeenCalled()
})

it('shows error alert with retry and clears stale summary when textVersion changes', async () => {
  f.requestPostSummary
    .mockRejectedValueOnce(new ApiError(503, 'Hệ thống đang bận, vui lòng thử lại sau', null))
    .mockResolvedValueOnce({
      postId: 12,
      summary: 'Tóm tắt mới sau khi thử lại.',
      createdAt: '2026-12-12T04:01:00Z',
      expiresAt: '2026-12-13T04:01:00Z',
      textVersion: 1,
      disclaimer: 'Tóm tắt chưa bao gồm nội dung tệp đính kèm',
    })

  const { rerender } = render(
    <MemoryRouter>
      <PostSummaryPanel open postId={12} textVersion={1} onClose={() => {}} />
    </MemoryRouter>,
  )

  expect(await screen.findByText('Hệ thống đang bận, vui lòng thử lại sau')).toBeTruthy()
  expect(screen.getByText('Chưa tạo được tóm tắt. Bạn vẫn đọc được toàn bộ bài viết.')).toBeTruthy()

  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Thử lại' }))
  })

  expect(await screen.findByText('Tóm tắt mới sau khi thử lại.')).toBeTruthy()

  f.requestPostSummary.mockResolvedValueOnce({
    postId: 12,
    summary: 'Tóm tắt cho phiên bản chữ mới.',
    createdAt: '2026-12-12T04:02:00Z',
    expiresAt: '2026-12-13T04:02:00Z',
    textVersion: 2,
    disclaimer: 'Tóm tắt chưa bao gồm nội dung tệp đính kèm',
  })

  rerender(
    <MemoryRouter>
      <PostSummaryPanel open postId={12} textVersion={2} onClose={() => {}} />
    </MemoryRouter>,
  )

  expect(await screen.findByText('Tóm tắt cho phiên bản chữ mới.')).toBeTruthy()
})

it('clears access and hides retry on 403/404, and prompts login on 401', async () => {
  f.requestPostSummary.mockRejectedValueOnce(new ApiError(403, 'Bạn không có quyền xem bài viết này', null))

  const { rerender } = render(
    <MemoryRouter>
      <PostSummaryPanel open postId={12} textVersion={1} onClose={() => {}} />
    </MemoryRouter>,
  )

  expect(await screen.findByText('Bạn không có quyền xem bài viết này')).toBeTruthy()
  expect(screen.queryByRole('button', { name: 'Thử lại' })).toBeNull()

  f.requestPostSummary.mockRejectedValueOnce(new ApiError(401, 'Chưa đăng nhập', null))
  rerender(
    <MemoryRouter>
      <PostSummaryPanel open postId={13} textVersion={1} onClose={() => {}} />
    </MemoryRouter>,
  )

  expect(await screen.findByText('Đăng nhập để xem tóm tắt bài viết bằng AI.')).toBeTruthy()
  expect(screen.getByRole('button', { name: 'Đăng nhập' })).toBeTruthy()
})

it('offers retry on 409 stale content conflict and discards late responses from previous generation', async () => {
  let resolveSlow: ((value: unknown) => void) | null = null
  f.requestPostSummary.mockImplementationOnce(
    () =>
      new Promise((resolve) => {
        resolveSlow = resolve
      }),
  )

  render(
    <MemoryRouter>
      <PostSummaryPanel open postId={12} textVersion={1} onClose={() => {}} />
    </MemoryRouter>,
  )

  // Simulate route/auth generation change while request is in flight
  f.generation = 2
  await act(async () => {
    resolveSlow?.({
      postId: 12,
      summary: 'Kết quả cũ phải bị bỏ qua.',
      createdAt: '2026-12-12T04:00:00Z',
      expiresAt: '2026-12-13T04:00:00Z',
      textVersion: 1,
      disclaimer: 'Tóm tắt chưa bao gồm nội dung tệp đính kèm',
    })
  })
  expect(screen.queryByText('Kết quả cũ phải bị bỏ qua.')).toBeNull()

  cleanup()
  f.generation = 1
  f.requestPostSummary.mockRejectedValueOnce(new ApiError(409, 'Nội dung bài viết đã thay đổi, vui lòng thử lại', null))

  render(
    <MemoryRouter>
      <PostSummaryPanel open postId={14} textVersion={1} onClose={() => {}} />
    </MemoryRouter>,
  )

  expect(await screen.findByText('Nội dung bài viết đã thay đổi, vui lòng thử lại')).toBeTruthy()
  expect(screen.getByRole('button', { name: 'Thử lại' })).toBeTruthy()
})

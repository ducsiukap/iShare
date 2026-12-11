import { useState } from 'react'
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import type { PollView } from '../types'
import { PollManagementPanel } from './PollManagementPanel'

const f = vi.hoisted(() => ({
  changeDeadline: vi.fn(),
  closeNow: vi.fn(),
  appendOption: vi.fn(),
  generation: 1,
  session: {
    epoch: 'one',
    status: 'ready',
    user: { id: 10, username: 'author', displayName: 'Author' },
    access: { destination: 'APP' },
  },
}))

vi.mock('../api', () => ({
  changePollDeadline: f.changeDeadline,
  closePollNow: f.closeNow,
  appendPollOption: f.appendOption,
}))

vi.mock('@/shared/auth', () => ({ useSession: () => f.session }))
vi.mock('@/shared/authCoordinator', () => ({
  authCoordinator: {
    getSession: () => f.session,
    captureGeneration: () => f.generation,
  },
}))

const OPEN_POLL: PollView = {
  id: 50,
  allowMultiple: false,
  showResultBeforeVote: false,
  expiresAt: '2026-12-20T12:00:00Z',
  closed: false,
  options: [
    { id: 101, label: 'Phương án A' },
    { id: 102, label: 'Phương án B' },
  ],
  ownOptionIds: [],
  canViewResults: false,
  results: null,
  totalSelections: null,
}

function Harness({ initial = OPEN_POLL }: { initial?: PollView }) {
  const [poll, setPoll] = useState(initial)
  return <PollManagementPanel postId={12} poll={poll} onPollChange={setPoll} />
}

beforeEach(() => {
  f.generation = 1
  f.session.epoch = 'one'
  f.changeDeadline.mockReset()
  f.closeNow.mockReset()
  f.appendOption.mockReset()
})

afterEach(() => {
  cleanup()
  vi.resetAllMocks()
})

it('appends option and closes poll immediately', async () => {
  const withAdded: PollView = {
    ...OPEN_POLL,
    options: [...OPEN_POLL.options, { id: 103, label: 'Phương án C' }],
  }
  const closed: PollView = { ...withAdded, closed: true }
  f.appendOption.mockResolvedValueOnce(withAdded)
  f.closeNow.mockResolvedValueOnce(closed)

  render(<Harness />)

  fireEvent.change(screen.getByLabelText('Thêm lựa chọn mới'), {
    target: { value: 'Phương án C' },
  })
  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Thêm lựa chọn' }))
  })
  expect(f.appendOption).toHaveBeenCalledWith(12, 'Phương án C')

  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Kết thúc ngay' }))
  })
  expect(f.closeNow).toHaveBeenCalledWith(12)
  expect(screen.queryByText('Quản lý bình chọn')).toBeNull()
})

it('hides append option when poll already has 10 options and shows error on failure', async () => {
  const fullPoll: PollView = {
    ...OPEN_POLL,
    options: Array.from({ length: 10 }, (_, idx) => ({ id: idx + 1, label: `Opt ${idx + 1}` })),
  }
  f.changeDeadline.mockRejectedValue(new ApiError(400, 'Thời hạn bình chọn không được ở quá khứ', null))

  render(<Harness initial={fullPoll} />)
  expect(screen.queryByLabelText('Thêm lựa chọn mới')).toBeNull()

  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Cập nhật hạn' }))
  })
  expect(await screen.findByText('Thời hạn bình chọn không được ở quá khứ')).toBeTruthy()
})

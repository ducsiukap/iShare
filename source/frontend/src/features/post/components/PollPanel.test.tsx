import { useState } from 'react'
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import type { PollView } from '../types'
import { PollPanel } from './PollPanel'

const f = vi.hoisted(() => ({
  votePoll: vi.fn(),
  generation: 1,
  session: {
    epoch: 'one',
    status: 'ready',
    user: { id: 10, username: 'member', displayName: 'Member' },
    access: { destination: 'APP' },
  },
}))

vi.mock('../api', () => ({
  votePoll: f.votePoll,
}))

vi.mock('@/shared/auth', () => ({ useSession: () => f.session }))
vi.mock('@/shared/authCoordinator', () => ({
  authCoordinator: {
    getSession: () => f.session,
    captureGeneration: () => f.generation,
  },
}))

const INITIAL_POLL: PollView = {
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

function Harness({ initial = INITIAL_POLL }: { initial?: PollView }) {
  const [poll, setPoll] = useState(initial)
  return <PollPanel postId={12} poll={poll} onPollChange={setPoll} />
}

beforeEach(() => {
  f.generation = 1
  f.session.epoch = 'one'
  f.votePoll.mockReset()
})

afterEach(() => {
  cleanup()
  vi.resetAllMocks()
})

it('votes and withdraws vote updating results visibility', async () => {
  const votedPoll: PollView = {
    ...INITIAL_POLL,
    ownOptionIds: [101],
    canViewResults: true,
    results: [
      { optionId: 101, count: 1, percentage: 100 },
      { optionId: 102, count: 0, percentage: 0 },
    ],
    totalSelections: 1,
  }
  f.votePoll.mockResolvedValueOnce(votedPoll).mockResolvedValueOnce(INITIAL_POLL)

  render(<Harness />)

  fireEvent.click(screen.getByLabelText('Phương án A'))
  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Bình chọn' }))
  })

  expect(f.votePoll).toHaveBeenCalledWith(12, [101])
  expect(await screen.findByText(/100%/)).toBeTruthy()

  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Bỏ chọn' }))
  })

  expect(f.votePoll).toHaveBeenLastCalledWith(12, [])
  expect(screen.queryByText(/100%/)).toBeNull()
})

it('shows inline error and keeps state on failure', async () => {
  f.votePoll.mockRejectedValue(new ApiError(409, 'Bình chọn đã kết thúc', null))

  render(<Harness />)
  fireEvent.click(screen.getByLabelText('Phương án A'))
  await act(async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Bình chọn' }))
  })

  expect(await screen.findByText('Bình chọn đã kết thúc')).toBeTruthy()
})

it('discards stale vote response when epoch changes', async () => {
  let resolve!: (value: PollView) => void
  f.votePoll.mockReturnValue(new Promise<PollView>((r) => { resolve = r }))

  render(<Harness />)
  fireEvent.click(screen.getByLabelText('Phương án A'))
  fireEvent.click(screen.getByRole('button', { name: 'Bình chọn' }))

  f.session.epoch = 'two'
  f.generation++

  await act(async () => {
    resolve({
      ...INITIAL_POLL,
      ownOptionIds: [101],
      canViewResults: true,
      results: [
        { optionId: 101, count: 1, percentage: 100 },
        { optionId: 102, count: 0, percentage: 0 },
      ],
      totalSelections: 1,
    })
  })

  expect(screen.queryByText(/100%/)).toBeNull()
})

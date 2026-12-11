import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { DeactivateAccountAction } from './DeactivateAccountAction'
const f = vi.hoisted(() => ({ deactivate: vi.fn(), clear: vi.fn(), generation: 1, session: { epoch: 'one' } }))
vi.mock('../api', () => ({ deactivateSelf: f.deactivate }))
vi.mock('@/shared/auth', () => ({ useSession: () => f.session }))
vi.mock('@/shared/authCoordinator', () => ({ authCoordinator: { getSession: () => f.session, captureGeneration: () => f.generation, clearAfterDeactivation: f.clear } }))
beforeEach(() => { f.session.epoch = 'one'; f.generation = 1; f.deactivate.mockResolvedValue({ status: 'DEACTIVATED', reactivationEndsAt: '2026-12-25T00:00:00Z' }); f.clear.mockResolvedValue('cleared') })
afterEach(() => { cleanup(); vi.resetAllMocks() })
it('only deactivates on click and cleans exactly the confirmed epoch', async () => {
  render(<DeactivateAccountAction />); expect(f.deactivate).not.toHaveBeenCalled()
  await act(async () => { fireEvent.click(screen.getByRole('button')) })
  expect(f.deactivate).toHaveBeenCalledTimes(1); expect(f.clear).toHaveBeenCalledExactlyOnceWith('one')
})
it('does not clear or automatically replay an uncertain command', async () => {
  f.deactivate.mockRejectedValue(new Error('timeout')); render(<DeactivateAccountAction />)
  await act(async () => { fireEvent.click(screen.getByRole('button')) })
  expect(screen.getByText(/Chưa xác nhận được kết quả vô hiệu hóa/)).toBeTruthy(); expect(f.clear).not.toHaveBeenCalled(); expect(f.deactivate).toHaveBeenCalledTimes(1)
})
it('ignores success from a superseded session', async () => {
  let resolve!: (value: unknown) => void
  f.deactivate.mockReturnValue(new Promise((r) => { resolve = r })); render(<DeactivateAccountAction />)
  fireEvent.click(screen.getByRole('button')); f.session.epoch = 'two'; f.generation++
  await act(async () => { resolve({ status: 'DEACTIVATED', reactivationEndsAt: '2026-12-25T00:00:00Z' }) }); expect(f.clear).not.toHaveBeenCalled()
})

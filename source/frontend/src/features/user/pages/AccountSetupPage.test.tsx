import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { MemoryRouter, Route, Routes } from 'react-router'
import AccountSetupPage from './AccountSetupPage'
import { ApiError } from '@/shared/api'
const f = vi.hoisted(() => ({ complete: vi.fn(), merge: vi.fn(), session: { epoch: 'setup-one' } }))
vi.mock('../api', () => ({ completeAccountSetup: f.complete }))
vi.mock('@/shared/auth', () => ({ useSession: () => f.session }))
vi.mock('@/shared/authCoordinator', () => ({ authCoordinator: { getSession: () => f.session, mergeIfEpoch: f.merge } }))
beforeEach(() => { f.session = { epoch: 'setup-one' }; f.complete.mockResolvedValue({ user: { id: 1 }, access: { destination: 'APP', policyVersionId: null } }); f.merge.mockResolvedValue(true) })
afterEach(() => { cleanup(); vi.resetAllMocks() })
it('submits text only and awaits an epoch-scoped snapshot before entering APP', async () => {
  render(<MemoryRouter initialEntries={['/register/setup']}><Routes>
    <Route path="/register/setup" element={<AccountSetupPage />} />
    <Route path="/" element={<div>app destination</div>} />
  </Routes></MemoryRouter>)
  fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'Member_01' } })
  fireEvent.change(screen.getByLabelText('Tên hiển thị'), { target: { value: 'Nguyễn An' } })
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Hoàn tất' })) })
  expect(f.complete).toHaveBeenCalledWith({ username: 'Member_01', displayName: 'Nguyễn An', bio: '', gradeLevel: null })
  expect(f.merge).toHaveBeenCalledWith(expect.objectContaining({ access: { destination: 'APP', policyVersionId: null } }), 'setup-one')
  expect(await screen.findByText('app destination')).toBeTruthy()
})
it('does not carry one account draft into another setup epoch', () => {
  const tree = () => <MemoryRouter><AccountSetupPage /></MemoryRouter>
  const { rerender } = render(tree())
  fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'old_account_draft' } })
  f.session = { epoch: 'setup-two' }
  rerender(tree())
  expect((screen.getByLabelText('Username') as HTMLInputElement).value).toBe('')
})
it('shows a username conflict at the field and keeps the draft for correction', async () => {
  f.complete.mockRejectedValue(new ApiError(409, 'conflict', null))
  render(<MemoryRouter><AccountSetupPage /></MemoryRouter>)
  fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'taken_name' } })
  fireEvent.change(screen.getByLabelText('Tên hiển thị'), { target: { value: 'Valid Name' } })
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Hoàn tất' })) })
  expect(screen.getByText('Tên người dùng đã được sử dụng.')).toBeTruthy()
  expect((screen.getByLabelText('Username') as HTMLInputElement).value).toBe('taken_name')
})

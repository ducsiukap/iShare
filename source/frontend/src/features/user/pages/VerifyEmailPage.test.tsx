import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { MemoryRouter, Route, Routes } from 'react-router'
import VerifyEmailPage from './VerifyEmailPage'
import { ApiError } from '@/shared/api'
const f = vi.hoisted(() => ({ consume: vi.fn(), capture: vi.fn(), status: vi.fn(), resend: vi.fn(),
  session: { epoch: 'old' as string | null, access: { destination: 'VERIFY_EMAIL' } } }))
vi.mock('../api', () => ({ getVerificationStatus: f.status, resendVerification: f.resend }))
vi.mock('../verificationFlow', () => ({ captureVerificationProof: f.capture, verificationFlow: { consume: f.consume } }))
vi.mock('@/shared/auth', () => ({ useSession: () => f.session }))
vi.mock('@/shared/authCoordinator', () => ({ authCoordinator: { getSession: () => f.session, registerCleanup: () => () => undefined } }))
const meta = { email: 'fixture@example.test', sentAt: '2000-01-01T00:00:00Z', nextResendAt: '2000-01-01T00:01:00Z', delivery: 'SENT' }
beforeEach(() => { f.session = { epoch: 'old', access: { destination: 'VERIFY_EMAIL' } }; f.capture.mockReturnValue('proof'); f.status.mockResolvedValue({ ...meta, delivery: 'UNCONFIRMED' }); f.resend.mockResolvedValue(meta) })
afterEach(() => { cleanup(); vi.resetAllMocks() })
it.each([null, 'old'])('routes verification to setup for starting epoch %s', async (epoch) => {
  f.session = { epoch, access: { destination: 'VERIFY_EMAIL' } }
  f.consume.mockImplementation(async () => { f.session = { epoch: 'new', access: { destination: 'SETUP' } }; return true })
  render(<MemoryRouter initialEntries={['/verify-email']}><Routes>
    <Route path="/verify-email" element={<VerifyEmailPage />} />
    <Route path="/register/setup" element={<div>setup destination</div>} />
  </Routes></MemoryRouter>)
  expect(await screen.findByText('setup destination')).toBeTruthy()
  expect(f.consume).toHaveBeenCalledTimes(1)
})
it('offers current-actor resend after an expired proof without automatically replaying it', async () => {
  f.consume.mockRejectedValue(new ApiError(410, 'expired', null))
  render(<MemoryRouter initialEntries={['/verify-email']}><VerifyEmailPage /></MemoryRouter>)
  await screen.findByRole('alert')
  await waitFor(() => expect((screen.getByRole('button', { name: 'Gửi lại email' }) as HTMLButtonElement).disabled).toBe(false))
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Gửi lại email' })) })
  expect(f.resend).toHaveBeenCalledTimes(1)
  expect(f.consume).toHaveBeenCalledTimes(1)
})
it('retains a known SENT receipt from the same session when rechecking the same link', async () => {
  f.capture.mockReturnValue(null)
  render(<MemoryRouter initialEntries={[{ pathname: '/register/verify', state: { verification: meta, verificationEpoch: 'old' } }]}><VerifyEmailPage /></MemoryRouter>)
  await screen.findByText('fixture@example.test')
  await waitFor(() => expect(f.status).toHaveBeenCalledTimes(1))
  expect(screen.queryByText('Chưa xác nhận được trạng thái gửi email.')).toBeNull()
})

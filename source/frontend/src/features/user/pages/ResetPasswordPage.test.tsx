import { StrictMode } from 'react'
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import ResetPasswordPage from './ResetPasswordPage'
import ForgotPasswordPage from './ForgotPasswordPage'
const f = vi.hoisted(() => ({ reset: vi.fn(), install: vi.fn(), request: vi.fn(), generation: 1 }))
vi.mock('../api', () => ({ resetPassword: f.reset, installNewSession: f.install, requestPasswordReset: f.request }))
vi.mock('@/shared/authCoordinator', () => ({ authCoordinator: { captureGeneration: () => f.generation } }))
const proof = 'A'.repeat(43)
beforeEach(() => { f.generation = 1; f.reset.mockResolvedValue({ access: { destination: 'BANNED' } }); f.install.mockResolvedValue(true); f.request.mockResolvedValue({ next: 'CHECK_EMAIL' }) })
afterEach(() => { cleanup(); vi.resetAllMocks() })
function page() { return <StrictMode><MemoryRouter initialEntries={[`/reset-password?token=${proof}`]}><Routes><Route path="/reset-password" element={<ResetPasswordPage />} /><Route path="/banned" element={<p>restricted destination</p>} /></Routes></MemoryRouter></StrictMode> }
function fill() {
  fireEvent.change(screen.getByLabelText('Mật khẩu mới'), { target: { value: ' new raw 😀 ' } })
  fireEvent.change(screen.getByLabelText('Nhập lại mật khẩu mới'), { target: { value: ' new raw 😀 ' } })
}
it('scrubs URL, never consumes proof on mount/StrictMode and submits once before routing restricted auth', async () => {
  render(page()); expect(window.location.search + window.location.hash).toBe(''); expect(f.reset).not.toHaveBeenCalled(); fill()
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Đặt lại mật khẩu' })) })
  expect(f.reset).toHaveBeenCalledExactlyOnceWith(proof, ' new raw 😀 ', ' new raw 😀 ')
  expect(f.install).toHaveBeenCalledWith(expect.objectContaining({ access: { destination: 'BANNED' } }), 1)
  expect(await screen.findByText('restricted destination')).toBeTruthy()
})
it('keeps password and proof on uncertain outcome, with no automatic replay', async () => {
  f.reset.mockRejectedValue(new Error('timeout')); render(page()); fill()
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Đặt lại mật khẩu' })) })
  expect((screen.getByLabelText('Mật khẩu mới') as HTMLInputElement).value).toBe(' new raw 😀 ')
  expect(screen.getByText(/Chưa xác nhận được kết quả đặt lại/)).toBeTruthy(); expect(f.reset).toHaveBeenCalledTimes(1); expect(f.install).not.toHaveBeenCalled()
})
it('explains committed reset when storing its session fails and clears secrets', async () => {
  f.install.mockResolvedValue(false); render(page()); fill()
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Đặt lại mật khẩu' })) })
  expect(screen.getByText(/Mật khẩu đã được đặt lại nhưng/)).toBeTruthy(); expect(screen.queryByLabelText('Mật khẩu mới')).toBeNull()
})
it('ignores an old-generation response', async () => {
  let resolve!: (value: unknown) => void
  f.reset.mockReturnValue(new Promise((r) => { resolve = r })); render(page()); fill()
  fireEvent.click(screen.getByRole('button', { name: 'Đặt lại mật khẩu' })); f.generation++
  await act(async () => { resolve({ access: { destination: 'APP' } }) }); expect(f.install).not.toHaveBeenCalled()
})
it('forgot form submits once and shows privacy-safe CHECK_EMAIL', async () => {
  render(<MemoryRouter><ForgotPasswordPage /></MemoryRouter>)
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'member@example.test' } })
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Gửi liên kết đặt lại mật khẩu' })) })
  expect(f.request).toHaveBeenCalledExactlyOnceWith('member@example.test')
  expect(screen.getByText(/Nếu tài khoản đủ điều kiện/)).toBeTruthy()
})

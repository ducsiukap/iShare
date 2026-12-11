import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import ReactivatePage from './ReactivatePage'
import { ApiError } from '@/shared/api'
const f = vi.hoisted(() => ({ request: vi.fn(), confirm: vi.fn(), install: vi.fn(), generation: 1 }))
vi.mock('../api', () => ({ requestReactivationCode: f.request, confirmReactivation: f.confirm, installNewSession: f.install }))
vi.mock('@/shared/authCoordinator', () => ({ authCoordinator: { captureGeneration: () => f.generation } }))
beforeEach(() => { f.generation = 1; f.request.mockResolvedValue({ next: 'CHECK_EMAIL', serverNow: '2026-12-10T00:00:00Z', nextResendAt: '2026-12-10T00:01:00Z' }); f.confirm.mockResolvedValue({ access: { destination: 'SETUP' } }); f.install.mockResolvedValue(true) })
afterEach(() => { cleanup(); vi.resetAllMocks() })
function page() { return <MemoryRouter><Routes><Route path="/" element={<ReactivatePage />} /><Route path="/register/setup" element={<p>setup lane</p>} /></Routes></MemoryRouter> }
async function request() {
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'member@example.test' } })
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Gửi mã kích hoạt' })) })
}
it('never sends on mount and keeps leading zeros while installing auth in its generation', async () => {
  render(page()); expect(f.request).not.toHaveBeenCalled(); await request()
  expect(screen.getByRole('button', { name: /60/ }).hasAttribute('disabled')).toBe(true)
  fireEvent.change(screen.getByLabelText('Mã kích hoạt'), { target: { value: '000123' } })
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Kích hoạt lại tài khoản' })) })
  expect(f.confirm).toHaveBeenCalledExactlyOnceWith('member@example.test', '000123')
  expect(f.install).toHaveBeenCalledWith(expect.anything(), 1); expect(await screen.findByText('setup lane')).toBeTruthy()
})
it('shows server-owned wrong-code budget and disables invalidated code without retry', async () => {
  f.confirm.mockRejectedValue(new ApiError(400, 'wrong', { remainingAttempts: 0 })); render(page()); await request()
  fireEvent.change(screen.getByLabelText('Mã kích hoạt'), { target: { value: '000124' } })
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Kích hoạt lại tài khoản' })) })
  expect(screen.getByText(/Mã đã mất hiệu lực/)).toBeTruthy(); expect(screen.getByRole('button', { name: 'Kích hoạt lại tài khoản' }).hasAttribute('disabled')).toBe(true); expect(f.confirm).toHaveBeenCalledTimes(1)
})
it('retains code on unknown response and ignores stale-generation success', async () => {
  f.confirm.mockRejectedValueOnce(new Error('timeout')); render(page()); await request()
  fireEvent.change(screen.getByLabelText('Mã kích hoạt'), { target: { value: '000123' } })
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Kích hoạt lại tài khoản' })) })
  expect((screen.getByLabelText('Mã kích hoạt') as HTMLInputElement).value).toBe('000123'); expect(f.install).not.toHaveBeenCalled()
  let resolve!: (value: unknown) => void
  f.confirm.mockReturnValue(new Promise((r) => { resolve = r }))
  fireEvent.click(screen.getByRole('button', { name: 'Kích hoạt lại tài khoản' })); f.generation++
  await act(async () => { resolve({ access: { destination: 'APP' } }) }); expect(f.install).not.toHaveBeenCalled()
})

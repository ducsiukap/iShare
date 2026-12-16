import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { MemoryRouter, Route, Routes } from 'react-router'
import RegisterPage from './RegisterPage'
import { ApiError } from '@/shared/api'

const f = vi.hoisted(() => ({ policy: vi.fn(), register: vi.fn(), install: vi.fn(), invalidate: vi.fn() }))
vi.mock('../api', () => ({ getCurrentPolicy: f.policy, registerEmail: f.register, installNewSession: f.install }))
vi.mock('@/shared/auth', () => ({ captureGeneration: () => 7, invalidateGeneration: f.invalidate, getSession: () => ({ epoch: 'registered' }), getToken: () => 'test-pair' }))
beforeEach(() => {
  f.policy.mockResolvedValue({ id: 1, version: 'fixture', content: 'Text', releasedAt: '2026-12-01T00:00:00Z' })
  f.register.mockResolvedValue({ email: 'new@example.test', sentAt: '2026-12-08T00:00:00Z', nextResendAt: '2026-12-08T00:01:00Z', delivery: 'UNCONFIRMED', auth: { accessToken: 'test-pair' } })
  f.install.mockResolvedValue(true)
})
afterEach(() => { cleanup(); vi.resetAllMocks() })
it('requires explicit policy consent and installs only the registration response generation', async () => {
  render(<MemoryRouter initialEntries={['/register']}><Routes>
    <Route path="/register" element={<RegisterPage />} />
    <Route path="/register/verify" element={<div>verification destination</div>} />
  </Routes></MemoryRouter>)
  await waitFor(() => expect((screen.getByRole('checkbox') as HTMLInputElement).disabled).toBe(false))
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'new@example.test' } })
  fireEvent.change(screen.getByLabelText('Mật khẩu'), { target: { value: 'fixture password 2026' } })
  const submit = screen.getByRole('button', { name: 'Tạo tài khoản' })
  expect((submit as HTMLButtonElement).disabled).toBe(true)
  fireEvent.click(screen.getByRole('checkbox'))
  await act(async () => { fireEvent.click(submit) })
  expect(f.register).toHaveBeenCalledWith(expect.objectContaining({ email: 'new@example.test', repeatPassword: 'fixture password 2026', policyAccepted: true, policyVersionId: 1 }))
  expect(f.install).toHaveBeenCalledWith({ accessToken: 'test-pair' }, 7)
  expect(await screen.findByText('verification destination')).toBeTruthy()
})
it('does not install a delayed registration response after the form has been left', async () => {
  let finish!: (value: unknown) => void
  f.register.mockImplementation(() => new Promise((resolve) => { finish = resolve }))
  const { unmount } = render(<MemoryRouter><RegisterPage /></MemoryRouter>)
  await waitFor(() => expect((screen.getByRole('checkbox') as HTMLInputElement).disabled).toBe(false))
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'new@example.test' } })
  fireEvent.change(screen.getByLabelText('Mật khẩu'), { target: { value: 'fixture password 2026' } })
  fireEvent.click(screen.getByRole('checkbox'))
  fireEvent.click(screen.getByRole('button', { name: 'Tạo tài khoản' }))
  unmount()
  expect(f.invalidate).toHaveBeenCalledTimes(1)
  await act(async () => { finish({ auth: { accessToken: 'late-response' } }) })
  expect(f.install).not.toHaveBeenCalled()
})
it('explains an email conflict without clearing the entered email', async () => {
  f.register.mockRejectedValue(new ApiError(409, 'conflict', null))
  render(<MemoryRouter><RegisterPage /></MemoryRouter>)
  await waitFor(() => expect((screen.getByRole('checkbox') as HTMLInputElement).disabled).toBe(false))
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'taken@example.test' } })
  fireEvent.change(screen.getByLabelText('Mật khẩu'), { target: { value: 'fixture password 2026' } })
  fireEvent.click(screen.getByRole('checkbox'))
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Tạo tài khoản' })) })
  expect(screen.getByText('Email đã được sử dụng.')).toBeTruthy()
  expect(screen.queryByText('Hệ thống đang bận, vui lòng thử lại sau')).toBeNull()
  expect((screen.getByLabelText('Email') as HTMLInputElement).value).toBe('taken@example.test')
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'another@example.test' } })
  expect(screen.queryByText('Email đã được sử dụng.')).toBeNull()
})

it('uses approved register copy without document titles or internal policy metadata',async()=>{
 f.policy.mockResolvedValue({id:1,version:'ACCEPTANCE-TEST-ONLY-private-fixture',content:'Text',releasedAt:'2026-12-01T00:00:00Z'})
 render(<MemoryRouter><RegisterPage/></MemoryRouter>)
 await waitFor(()=>expect((screen.getByRole('checkbox') as HTMLInputElement).disabled).toBe(false))
 expect(screen.getByRole('heading',{level:1}).textContent).toBe('Tạo tài khoản iShare')
 expect(screen.queryByText(/ACCEPTANCE-TEST-ONLY/)).toBeNull()
 expect(screen.queryByLabelText('Nhập lại mật khẩu')).toBeNull()
 expect(screen.getByText('Nơi học sinh hỏi đáp và chia sẻ kiến thức.')).toBeTruthy()
 expect(screen.getByRole('button',{name:'Đăng ký bằng Google'})).toBeTruthy()
})

it('matches artboard card grouping, divider and full-width primary action',async()=>{
 render(<MemoryRouter><RegisterPage/></MemoryRouter>)
 await waitFor(()=>expect((screen.getByRole('checkbox') as HTMLInputElement).disabled).toBe(false))
 const title=screen.getByRole('heading',{level:1})
 expect(title.closest('.user-heading')).toBeTruthy()
 expect(document.querySelector('.user-auth-divider')).toBeTruthy()
 expect(screen.getByRole('button',{name:'Tạo tài khoản'}).classList.contains('is-btn--block')).toBe(true)
})

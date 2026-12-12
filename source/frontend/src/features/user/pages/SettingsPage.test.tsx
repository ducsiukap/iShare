import { ToastHost } from '@/shared/ui'
import { MemoryRouter } from 'react-router'
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import SettingsPage from './SettingsPage'
const f = vi.hoisted(() => ({ settings: vi.fn(), change: vi.fn(), generation: 1, session: { epoch: 'one', status: 'ready' } }))
vi.mock('../api', () => ({ getPasswordSettings: f.settings, changePassword: f.change }))
vi.mock('@/shared/auth', () => ({ useSession: () => f.session }))
vi.mock('@/shared/authCoordinator', () => ({ authCoordinator: { getSession: () => f.session, captureGeneration: () => f.generation } }))
beforeEach(() => { f.session = { epoch: 'one', status: 'ready' }; f.generation = 1; f.settings.mockResolvedValue({ email: 'member@example.test', hasPassword: true, hasGoogle: true }); f.change.mockResolvedValue(undefined) })
afterEach(() => { cleanup(); vi.resetAllMocks() })
async function fill() {
  await screen.findByLabelText('Mật khẩu hiện tại')
  fireEvent.change(screen.getByLabelText('Mật khẩu hiện tại'), { target: { value: ' old raw ' } })
  fireEvent.change(screen.getByLabelText('Mật khẩu mới'), { target: { value: ' new raw 😀 ' } })
  fireEvent.change(screen.getByLabelText('Nhập lại mật khẩu mới'), { target: { value: ' new raw 😀 ' } })
}
it('submits exact raw strings once and clears only on confirmed success', async () => {
  render(<ToastHost><MemoryRouter><SettingsPage /></MemoryRouter></ToastHost>); await fill()
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Đổi mật khẩu' })) })
  expect(f.change).toHaveBeenCalledExactlyOnceWith({ oldPassword: ' old raw ', newPassword: ' new raw 😀 ', repeatPassword: ' new raw 😀 ' })
  expect((screen.getByLabelText('Mật khẩu hiện tại') as HTMLInputElement).value).toBe('')
  expect(screen.getByText('Đổi mật khẩu thành công.')).toBeTruthy()
})
it('hides password form for Google-only and distinguishes load failure', async () => {
  f.settings.mockResolvedValueOnce({ email: 'google@example.test', hasPassword: false, hasGoogle: true })
  const { unmount } = render(<ToastHost><MemoryRouter><SettingsPage /></MemoryRouter></ToastHost>)
  await screen.findByDisplayValue('google@example.test')
  expect(screen.queryByLabelText('Mật khẩu hiện tại')).toBeNull(); unmount()
  f.settings.mockRejectedValueOnce(new Error('network')); render(<ToastHost><MemoryRouter><SettingsPage /></MemoryRouter></ToastHost>)
  expect(await screen.findByText('Không thể tải cài đặt tài khoản.')).toBeTruthy()
})
it('retains draft for unknown outcome without retrying', async () => {
  f.change.mockRejectedValue(new Error('timeout')); render(<ToastHost><MemoryRouter><SettingsPage /></MemoryRouter></ToastHost>); await fill()
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Đổi mật khẩu' })) })
  expect((screen.getByLabelText('Mật khẩu hiện tại') as HTMLInputElement).value).toBe(' old raw ')
  expect(screen.getByText(/Chưa xác nhận được kết quả/)).toBeTruthy(); expect(f.change).toHaveBeenCalledTimes(1)
})
it('discards old epoch draft and ignores late success', async () => {
  let resolve!: () => void
  f.change.mockReturnValue(new Promise<void>((r) => { resolve = r }))
  const { rerender } = render(<ToastHost><MemoryRouter><SettingsPage /></MemoryRouter></ToastHost>); await fill()
  fireEvent.click(screen.getByRole('button', { name: 'Đổi mật khẩu' }))
  f.session = { epoch: 'two', status: 'ready' }; f.generation++; rerender(<ToastHost><MemoryRouter><SettingsPage /></MemoryRouter></ToastHost>)
  await act(async () => { resolve() })
  expect((await screen.findByLabelText('Mật khẩu hiện tại') as HTMLInputElement).value).toBe('')
  expect(screen.queryByText('Đổi mật khẩu thành công.')).toBeNull()
})

it('uses the navigation shell and separate settings cards from the artboard',async()=>{
 render(<MemoryRouter><SettingsPage/></MemoryRouter>);await screen.findByLabelText('Mật khẩu hiện tại')
 expect(document.querySelector('.is-layout--two')).toBeTruthy()
 expect(document.querySelectorAll('.user-settings-section')).toHaveLength(3)
 expect(screen.getByRole('heading',{level:2,name:'Đổi mật khẩu'}).closest('form')).toBeTruthy()
})

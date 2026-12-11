import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import EditProfilePage from './EditProfilePage'
const f = vi.hoisted(() => ({ get: vi.fn(), update: vi.fn(), merge: vi.fn(), generation: 1, session: { epoch: 'one', status: 'ready', user: { id: 1, username: 'member', displayName: 'Member' }, access: { destination: 'APP' } } }))
vi.mock('../api', () => ({ getEditProfile: f.get, updateProfile: f.update }))
vi.mock('@/shared/auth', () => ({ useSession: () => f.session }))
vi.mock('@/shared/authCoordinator', () => ({ authCoordinator: { getSession: () => f.session, captureGeneration: () => f.generation, mergeIfEpoch: f.merge } }))
const base = { username: 'member', displayName: 'Member', bio: '', gradeLevel: null, avatarUrl: null }
beforeEach(() => { f.generation = 1; f.session.epoch = 'one'; f.get.mockResolvedValue(base); f.merge.mockResolvedValue(true); f.update.mockResolvedValue({ profile: { ...base, username: 'renamed' }, canonicalProfilePath: '/u/renamed' }) })
afterEach(() => { cleanup(); vi.resetAllMocks() })
function page() { return <MemoryRouter><Routes><Route path="/" element={<EditProfilePage />} /><Route path="/u/renamed" element={<p>canonical profile</p>} /></Routes></MemoryRouter> }
it('sends only dirty fields, updates session identity and follows confirmed canonical path', async () => {
  render(page()); await screen.findByLabelText('Username')
  fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'renamed' } })
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Lưu thay đổi' })) })
  expect(f.update).toHaveBeenCalledExactlyOnceWith({ username: 'renamed' }); expect(f.merge).toHaveBeenCalledWith(expect.objectContaining({ user: expect.objectContaining({ username: 'renamed' }) }), 'one'); expect(await screen.findByText('canonical profile')).toBeTruthy()
})
it('counts normalized graphemes while retaining raw draft and does not retry unknown save', async () => {
  f.update.mockRejectedValue(new Error('timeout')); render(page()); await screen.findByLabelText('Giới thiệu')
  const raw = '  👩🏽‍💻  '
  fireEvent.change(screen.getByLabelText('Giới thiệu'), { target: { value: raw } })
  expect(screen.getByText('1/155')).toBeTruthy(); expect((screen.getByLabelText('Giới thiệu') as HTMLTextAreaElement).value).toBe(raw)
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Lưu thay đổi' })) })
  expect(screen.getByText(/Chưa xác nhận được kết quả lưu/)).toBeTruthy(); expect(f.update).toHaveBeenCalledTimes(1); expect((screen.getByLabelText('Giới thiệu') as HTMLTextAreaElement).value).toBe(raw)
})
it('ignores late save from another epoch', async () => {
  let resolve!: (value: unknown) => void
  f.update.mockReturnValue(new Promise((r) => { resolve = r })); render(page()); await screen.findByLabelText('Username')
  fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'renamed' } }); fireEvent.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))
  f.session.epoch = 'two'; f.generation++
  await act(async () => { resolve({ profile: { ...base, username: 'renamed' }, canonicalProfilePath: '/u/renamed' }) }); expect(f.merge).not.toHaveBeenCalled(); expect(screen.queryByText('canonical profile')).toBeNull()
})

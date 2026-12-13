import { act, cleanup, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import ProfilePage from './ProfilePage'
import { ApiError } from '@/shared/api'
const f = vi.hoisted(() => ({ get: vi.fn(), generation: 1, session: { epoch: null as string | null } }))
vi.mock('../components/ProfilePosts', () => ({ ProfilePosts: () => <p>Danh sách bài viết</p> }))
vi.mock('../api', () => ({ getPublicProfile: f.get }))
vi.mock('@/shared/auth', () => ({ useSession: () => f.session }))
vi.mock('@/shared/authCoordinator', () => ({ authCoordinator: { captureGeneration: () => f.generation } }))
const base = { id: 1, username: 'member', displayName: 'Member', avatarUrl: null, bio: 'Public bio', gradeLevel: null, joinedAt: '2026-12-01T00:00:00Z', points: 12, badges: [{ id: 4, name: 'Earned badge', earnedAt: '2026-12-02T00:00:00Z' }], weeklyTitle: null, followers: 3, following: 2, isOwner: false, isBanned: false, canMessage: false, tabs: ['posts'] }
beforeEach(() => { f.generation = 1; f.session = { epoch: null }; f.get.mockResolvedValue(base) })
afterEach(() => { cleanup(); vi.resetAllMocks() })
function page(name = 'member') { return <MemoryRouter key={name} initialEntries={[`/u/${name}`]}><Routes><Route path="/u/:username" element={<ProfilePage />} /></Routes></MemoryRouter> }
it('renders real public header and hides private tabs, with explicit unavailable content', async () => {
  render(page()); expect(await screen.findByRole('heading', { name: 'Member' })).toBeTruthy()
  expect(screen.getByText('Public bio')).toBeTruthy(); expect(screen.getByText('Earned badge')).toBeTruthy(); expect(screen.getByText('3 người theo dõi')).toBeTruthy()
  expect(screen.queryByRole('tab', { name: 'Đã lưu' })).toBeNull(); expect(screen.queryByRole('tab', { name: 'Đã xóa' })).toBeNull()
  expect(screen.getByText('Danh sách bài viết')).toBeTruthy()
})
it('uses server-derived ownership and banned label without enabling missing actions', async () => {
  f.get.mockResolvedValue({ ...base, isOwner: true, isBanned: true, tabs: ['posts', 'bookmark', 'deleted'] }); f.session.epoch = 'owner'
  render(page()); expect(await screen.findByText('Tài khoản đã bị khóa')).toBeTruthy(); expect(screen.getByRole('tab', { name: 'Đã lưu' })).toBeTruthy()
  expect(screen.getByRole('link', { name: 'Sửa hồ sơ' }).getAttribute('href')).toBe('/profile/edit')
})
it('does not substitute empty counts for errors or display late responses after navigation', async () => {
  let resolve!: (value: unknown) => void
  f.get.mockReturnValueOnce(new Promise((r) => { resolve = r })).mockRejectedValueOnce(new ApiError(404, 'missing', null))
  const { rerender } = render(page('old')); rerender(page('new'))
  expect(await screen.findByText('Người dùng không tồn tại.')).toBeTruthy()
  await act(async () => { resolve(base) }); expect(screen.queryByText('Public bio')).toBeNull(); expect(screen.queryByText('0 người theo dõi')).toBeNull()
})

it('places the profile in the user navigation shell with a horizontal identity card',async()=>{
 render(page());await screen.findByRole('heading',{name:'Member'})
 expect(document.querySelector('.is-layout--two')).toBeTruthy()
 expect(document.querySelector('.user-profile-header > .user-profile-content')).toBeTruthy()
})

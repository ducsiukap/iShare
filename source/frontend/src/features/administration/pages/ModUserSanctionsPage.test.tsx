import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, render, screen, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import '@/shared/i18n'
import { ApiError } from '@/shared/api'
import ModUserSanctionsPage from './ModUserSanctionsPage'
import type { UserSanctionsView } from '../types'

const h = vi.hoisted(() => ({ apiFetch: vi.fn() }))
vi.mock('@/shared/auth', async (original) => ({ ...(await original<typeof import('@/shared/auth')>()), useSession: () => ({ user: { id: 1, role: 'ADMIN' }, role: 'ADMIN', status: 'ready' }) }))
vi.mock('@/shared/api', async (original) => ({ ...(await original<typeof import('@/shared/api')>()), apiFetch: h.apiFetch }))

const ha = { userId: 2, username: 'ha_mod', displayName: 'Nguyễn Thu Hà', avatarUrl: null, status: 'ACTIVE' as const, role: 'MODERATOR' as const }
const record = (over: Partial<UserSanctionsView> = {}): UserSanctionsView => ({
  person: { userId: 4, username: 'binh_11', displayName: 'Lê Quốc Bình', avatarUrl: 'https://cdn.example/binh.webp', status: 'ACTIVE', role: 'USER' },
  standing: { level: 'MEDIUM', count: 3, probationEndsAt: '2026-12-23T01:00:00Z' },
  activeBan: null,
  warnings: [
    { id: 2, issuedAt: '2026-12-12T03:00:00Z', reason: 'Nhắn tin quấy rối', status: 'ACTIVE', levelAfter: 'MEDIUM', issuedByAi: false, issuedBy: ha, caseId: 7 },
    { id: 1, issuedAt: '2026-12-10T03:00:00Z', reason: 'Spam', status: 'REMOVED', levelAfter: 'LIGHT', issuedByAi: true, issuedBy: null, caseId: null },
  ],
  bans: [],
  ...over,
})

function show(path = '/mod/users/4') {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter initialEntries={[path]}>
        <Routes><Route path="/mod/users/:id" element={<ModUserSanctionsPage />} /></Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

beforeEach(() => { h.apiFetch.mockReset() })
afterEach(cleanup)

describe('ModUserSanctionsPage', () => {
  it('shows who it is, where they stand and every warning, newest first, with who issued it', async () => {
    h.apiFetch.mockResolvedValue(record())
    show()
    expect(await screen.findByRole('heading', { level: 1, name: 'Xử phạt người dùng' })).toBeTruthy()
    expect(screen.getByText('@binh_11')).toBeTruthy()
    expect(screen.getByText('MEDIUM (3 lần)')).toBeTruthy()
    expect(document.querySelector('img[src="https://cdn.example/binh.webp"]')).toBeTruthy()
    const warnings = screen.getByRole('table', { name: 'Các cảnh cáo của Lê Quốc Bình' })
    const rows = within(warnings).getAllByRole('row').slice(1)
    expect(rows).toHaveLength(2)
    expect(within(rows[0]).getByText('Nhắn tin quấy rối')).toBeTruthy()
    expect(within(rows[0]).getByRole('link', { name: 'Nguyễn Thu Hà' }).getAttribute('href')).toBe('/mod/users/2')
    expect(within(rows[0]).getByRole('link', { name: 'Vụ #7' }).getAttribute('href')).toBe('/mod/reports/7')
    expect(within(rows[1]).getByText('Hệ thống (AI)')).toBeTruthy()
    expect(within(rows[1]).getByText('Đã bỏ')).toBeTruthy()
  })

  it('says so when there is nothing yet', async () => {
    h.apiFetch.mockResolvedValue(record({ warnings: [], standing: { level: 'CLEAN', count: 0, probationEndsAt: null } }))
    show()
    expect(await screen.findByText('Chưa có cảnh cáo nào')).toBeTruthy()
    expect(screen.getByText('Chưa từng bị ban')).toBeTruthy()
    expect(screen.getByText('Sạch (0 lần)')).toBeTruthy()
  })

  it('shows an active ban with its end, and a permanent one as permanent', async () => {
    const ban = { id: 5, kind: 'TEMPORARY' as const, durationDays: 30, startedAt: '2026-12-01T01:00:00Z', endsAt: '2026-12-31T01:00:00Z', status: 'ACTIVE' as const, reason: 'Tái phạm', bannedBy: ha, caseId: 7 }
    h.apiFetch.mockResolvedValue(record({ activeBan: ban, bans: [ban] }))
    show()
    expect(await screen.findByText(/Đang bị ban đến/)).toBeTruthy()
    const bans = screen.getByRole('table', { name: 'Các lần ban của Lê Quốc Bình' })
    expect(within(bans).getByText('Ban 30 ngày')).toBeTruthy()
    expect(within(bans).getByText('Đang hiệu lực')).toBeTruthy()
    cleanup()
    const forever = { ...ban, kind: 'PERMANENT' as const, durationDays: null, endsAt: null }
    h.apiFetch.mockResolvedValue(record({ activeBan: forever, bans: [forever] }))
    show()
    expect(await screen.findByText('Đang bị ban vĩnh viễn')).toBeTruthy()
  })

  it('has no link to the public profile for an account that has none', async () => {
    h.apiFetch.mockResolvedValue(record({ person: { ...record().person, status: 'DEACTIVATED' } }))
    show()
    await screen.findByRole('heading', { level: 1, name: 'Xử phạt người dùng' })
    expect(screen.queryByRole('link', { name: 'Trang cá nhân' })).toBeNull()
  })

  it('opens the public profile in a new tab so the admin screen stays put', async () => {
    h.apiFetch.mockResolvedValue(record())
    show()
    const link = await screen.findByRole('link', { name: 'Trang cá nhân' })
    expect(link.getAttribute('href')).toBe('/u/binh_11')
    expect(link.getAttribute('target')).toBe('_blank')
  })

  it('shows not-found for an account the viewer may not open, and for a bad id', async () => {
    h.apiFetch.mockImplementation(async () => { throw new ApiError(404, 'x', null) })
    show()
    expect(await screen.findByText('Nội dung không tồn tại')).toBeTruthy()
    cleanup()
    show('/mod/users/abc')
    expect(await screen.findByText('Nội dung không tồn tại')).toBeTruthy()
  })
})

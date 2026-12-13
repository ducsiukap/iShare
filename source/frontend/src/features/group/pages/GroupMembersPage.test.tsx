import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import GroupMembersPage from './GroupMembersPage'

const f = vi.hoisted(() => ({
  getGroup: vi.fn(),
  listGroupMembers: vi.fn(),
  setGroupMemberRole: vi.fn(),
  kickGroupMember: vi.fn(),
  session: {
    epoch: 'u1',
    status: 'ready' as 'guest' | 'ready',
    user: { id: 1, username: 'an', displayName: 'An' } as { id: number; username: string; displayName: string } | null,
    access: { destination: 'APP' },
  },
}))

vi.mock('../api', () => ({
  getGroup: f.getGroup,
  listGroupMembers: f.listGroupMembers,
  setGroupMemberRole: f.setGroupMemberRole,
  kickGroupMember: f.kickGroupMember,
}))

vi.mock('@/shared/auth', () => ({ useSession: () => f.session }))

afterEach(() => {
  cleanup()
})

beforeEach(() => {
  f.getGroup.mockReset()
  f.listGroupMembers.mockReset()
  f.setGroupMemberRole.mockReset()
  f.kickGroupMember.mockReset()
  f.session = {
    epoch: 'u1',
    status: 'ready',
    user: { id: 1, username: 'an', displayName: 'An' },
    access: { destination: 'APP' },
  }
})

function renderMembers() {
  return render(
    <MemoryRouter initialEntries={['/g/5/members']}>
      <Routes>
        <Route path="/g/:id/members" element={<GroupMembersPage />} />
      </Routes>
    </MemoryRouter>,
  )
}

it('renders role badges and lets Owner appoint/demote GroupMod and kick members', async () => {
  f.getGroup.mockResolvedValue({
    id: 5,
    name: 'Ôn thi Toán',
    description: null,
    privacy: 'PUBLIC',
    modState: 'NORMAL',
    isPreApprovalOn: false,
    isAnonymousOn: true,
    viewerRole: 'OWNER',
    posts: [],
    nextCursor: null,
    allowedActions: ['MANAGE_MEMBERS'],
  })
  f.listGroupMembers.mockResolvedValue({
    items: [
      {
        memberId: 1,
        userId: 1,
        displayName: 'An',
        username: 'an_11',
        avatarUrl: null,
        profileUrl: '/u/an_11',
        role: 'OWNER',
        joinedAt: '2026-11-01T00:00:00Z',
        modAppointedAt: null,
        allowedActions: [],
      },
      {
        memberId: 2,
        userId: 2,
        displayName: 'Bình',
        username: 'binh_11',
        avatarUrl: null,
        profileUrl: '/u/binh_11',
        role: 'GROUP_MOD',
        joinedAt: '2026-11-01T00:00:00Z',
        modAppointedAt: '2026-11-02T00:00:00Z',
        allowedActions: ['DEMOTE_MOD', 'KICK'],
      },
      {
        memberId: 3,
        userId: 3,
        displayName: 'Chi',
        username: 'chi_11',
        avatarUrl: null,
        profileUrl: '/u/chi_11',
        role: 'MEMBER',
        joinedAt: '2026-11-03T00:00:00Z',
        modAppointedAt: null,
        allowedActions: ['APPOINT_MOD', 'KICK'],
      },
    ],
    nextCursor: null,
    viewerRole: 'OWNER',
  })
  f.setGroupMemberRole.mockResolvedValue({
    memberId: 3,
    userId: 3,
    role: 'GROUP_MOD',
    joinedAt: '2026-11-03T00:00:00Z',
    modAppointedAt: '2026-11-04T00:00:00Z',
  })
  f.kickGroupMember.mockResolvedValue({ groupId: 5, userId: 3, membershipActive: false })

  renderMembers()

  expect(await screen.findByText('An')).toBeTruthy()
  expect(screen.getByText('Owner')).toBeTruthy()
  expect(screen.getByText('Group Mod')).toBeTruthy()

  fireEvent.click(screen.getByRole('button', { name: 'Bổ nhiệm Group Mod' }))
  await waitFor(() => expect(f.setGroupMemberRole).toHaveBeenCalledWith(5, 3, { role: 'GROUP_MOD' }))

  fireEvent.click(screen.getAllByRole('button', { name: 'Gỡ Group Mod' })[0])
  await waitFor(() => expect(f.setGroupMemberRole).toHaveBeenCalledWith(5, 2, { role: 'MEMBER' }))

  const kickBtns = screen.getAllByRole('button', { name: 'Mời ra khỏi nhóm' })
  fireEvent.click(kickBtns[1])
  await waitFor(() => expect(f.kickGroupMember).toHaveBeenCalledWith(5, 3))
})

it('disables mutations when LOCKED and handles 403/visitor views', async () => {
  f.getGroup.mockResolvedValueOnce({
    id: 5,
    name: 'Ôn thi Toán',
    description: null,
    privacy: 'PUBLIC',
    modState: 'LOCKED',
    isPreApprovalOn: false,
    isAnonymousOn: true,
    viewerRole: 'OWNER',
    posts: [],
    nextCursor: null,
    allowedActions: ['MANAGE_MEMBERS'],
  })
  f.listGroupMembers.mockResolvedValueOnce({
    items: [
      {
        memberId: 3,
        userId: 3,
        displayName: 'Chi',
        username: 'chi_11',
        avatarUrl: null,
        profileUrl: '/u/chi_11',
        role: 'MEMBER',
        joinedAt: '2026-11-03T00:00:00Z',
        modAppointedAt: null,
        allowedActions: ['APPOINT_MOD', 'KICK'],
      },
    ],
    nextCursor: null,
    viewerRole: 'OWNER',
  })

  const { unmount } = renderMembers()
  expect(await screen.findByText('Nhóm đang bị khóa')).toBeTruthy()
  expect((screen.getByRole('button', { name: 'Mời ra khỏi nhóm' }) as HTMLButtonElement).disabled).toBe(true)
  unmount()

  f.getGroup.mockRejectedValueOnce(new ApiError(403, 'Không có quyền xem thành viên', null))
  renderMembers()
  expect(await screen.findByRole('heading', { name: 'Không có quyền xem thành viên' })).toBeTruthy()
})

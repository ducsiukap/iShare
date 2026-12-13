import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'

const apiFetchMock = vi.hoisted(() => vi.fn())

vi.mock('@/shared/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/shared/api')>()
  return {
    ...actual,
    apiFetch: apiFetchMock,
  }
})

import {
  approveGroupPost,
  approveJoinRequest,
  blockJoinUser,
  claimGroupPost,
  createGroup,
  deleteGroup,
  getGroup,
  getGroupInviteLink,
  getGroupSettings,
  getInvitePreview,
  getJoinOptions,
  getLeavePreview,
  inviteToGroup,
  joinGroup,
  kickGroupMember,
  leaveGroup,
  listGroupBlocks,
  listGroupMembers,
  listGroupQueue,
  listGroups,
  listJoinRequests,
  openGroupQueuePost,
  rejectGroupPost,
  rejectJoinRequest,
  removeGroupContent,
  setGroupMemberRole,
  unblockJoinUser,
  updateGroupSettings,
  withdrawJoinRequest,
} from './api'

describe('group api client', () => {
  beforeEach(() => {
    apiFetchMock.mockReset()
  })

  it('calls directory, create, detail, settings, and delete endpoints with expected paths and methods', async () => {
    apiFetchMock.mockResolvedValue({ items: [], nextCursor: null })
    await listGroups('cur-1')
    expect(apiFetchMock).toHaveBeenCalledWith('/groups', { query: { cursor: 'cur-1' } })

    apiFetchMock.mockResolvedValue({ id: 5 })
    await createGroup({ name: 'Toán 11', privacy: 'PUBLIC' })
    expect(apiFetchMock).toHaveBeenCalledWith('/groups', {
      method: 'POST',
      body: { name: 'Toán 11', privacy: 'PUBLIC' },
      handles: expect.any(Function),
    })

    await getGroup(5, 'cur-p')
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/5', {
      query: { cursor: 'cur-p' },
      handles: expect.any(Function),
    })

    await getGroupSettings(5)
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/5/settings', {
      handles: expect.any(Function),
    })

    await updateGroupSettings(5, {
      name: 'Toán 11A',
      description: 'Mô tả',
      privacy: 'PRIVATE',
      isPreApprovalOn: true,
      isAnonymousOn: false,
      joinQuestion: 'Lớp nào?',
    })
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/5/settings', {
      method: 'PATCH',
      body: {
        name: 'Toán 11A',
        description: 'Mô tả',
        privacy: 'PRIVATE',
        isPreApprovalOn: true,
        isAnonymousOn: false,
        joinQuestion: 'Lớp nào?',
      },
      handles: expect.any(Function),
    })

    await deleteGroup(5)
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/5', {
      method: 'DELETE',
      handles: expect.any(Function),
    })
  })

  it('calls join, invite, member, leave, queue, and content removal endpoints cleanly without auto-retry on mutations', async () => {
    apiFetchMock.mockResolvedValue({})

    await getJoinOptions(9)
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/join-options', { handles: expect.any(Function) })

    await joinGroup(9, { answer: '12A1' })
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/join', {
      method: 'POST',
      body: { answer: '12A1' },
      handles: expect.any(Function),
    })

    await withdrawJoinRequest(9, 12)
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/join-requests/12', {
      method: 'DELETE',
      handles: expect.any(Function),
    })

    await getGroupInviteLink(9)
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/invite-link', { handles: expect.any(Function) })

    await getInvitePreview('7KQ2')
    expect(apiFetchMock).toHaveBeenCalledWith('/group-invites/7KQ2', { handles: expect.any(Function) })

    await inviteToGroup(9, { userId: 33 })
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/invites', {
      method: 'POST',
      body: { userId: 33 },
      handles: expect.any(Function),
    })

    await listGroupMembers(9, 'c1')
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/members', { query: { cursor: 'c1' }, handles: expect.any(Function) })

    await listJoinRequests(9, 'c2')
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/join-requests', { query: { cursor: 'c2' }, handles: expect.any(Function) })

    await approveJoinRequest(9, 12)
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/join-requests/12/approve', { method: 'POST', handles: expect.any(Function) })

    await rejectJoinRequest(9, 12)
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/join-requests/12/reject', { method: 'POST', handles: expect.any(Function) })

    await listGroupBlocks(9)
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/blocks', { query: { cursor: undefined }, handles: expect.any(Function) })

    await blockJoinUser(9, 44)
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/blocks/44', { method: 'PUT', handles: expect.any(Function) })

    await unblockJoinUser(9, 44)
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/blocks/44', { method: 'DELETE', handles: expect.any(Function) })

    await setGroupMemberRole(9, 44, { role: 'GROUP_MOD' })
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/members/44/role', {
      method: 'PUT',
      body: { role: 'GROUP_MOD' },
      handles: expect.any(Function),
    })

    await kickGroupMember(9, 44)
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/members/44', { method: 'DELETE', handles: expect.any(Function) })

    await getLeavePreview(9)
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/leave-preview', { handles: expect.any(Function) })

    await leaveGroup(9, { newOwnerId: 44 })
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/leave', {
      method: 'POST',
      body: { newOwnerId: 44 },
      handles: expect.any(Function),
    })

    await listGroupQueue(9, 'q1')
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/queue', { query: { cursor: 'q1' }, handles: expect.any(Function) })

    await openGroupQueuePost(9, 77, { reviewVersion: 2 })
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/queue/77/open', {
      method: 'POST',
      body: { reviewVersion: 2 },
      handles: expect.any(Function),
    })

    await claimGroupPost(9, 77, { reviewVersion: 2 })
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/queue/77/claim', {
      method: 'POST',
      body: { reviewVersion: 2 },
      handles: expect.any(Function),
    })

    await approveGroupPost(9, 77, { reviewVersion: 2, holdVersion: 3 })
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/queue/77/approve', {
      method: 'POST',
      body: { reviewVersion: 2, holdVersion: 3 },
      handles: expect.any(Function),
    })

    await rejectGroupPost(9, 77, { reviewVersion: 2, holdVersion: 3, reason: 'Sai quy định' })
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/queue/77/reject', {
      method: 'POST',
      body: { reviewVersion: 2, holdVersion: 3, reason: 'Sai quy định' },
      handles: expect.any(Function),
    })

    await removeGroupContent(9, { targetType: 'POST', targetId: 77 })
    expect(apiFetchMock).toHaveBeenCalledWith('/groups/9/content-removals', {
      method: 'POST',
      body: { targetType: 'POST', targetId: 77 },
      handles: expect.any(Function),
    })
  })

  it('propagates ApiError with data.errors intact and performs zero auto-retry on mutation failure', async () => {
    const err = new ApiError(400, 'Dữ liệu không hợp lệ', {
      errors: [{ field: 'name', message: 'Tên nhóm không được trống' }],
    })
    apiFetchMock.mockRejectedValueOnce(err)

    await expect(createGroup({ name: '', privacy: 'PUBLIC' })).rejects.toMatchObject({
      status: 400,
      errors: [{ field: 'name', message: 'Tên nhóm không được trống' }],
    })
    expect(apiFetchMock).toHaveBeenCalledTimes(1)
  })
})

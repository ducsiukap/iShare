import { ApiError, apiFetch } from '@/shared/api'
import type {
  CreateGroupRequest,
  CreatedGroupView,
  GroupContentRemovalRequest,
  GroupContentRemovalView,
  GroupDeletionView,
  GroupDirectoryPage,
  GroupInviteLinkView,
  GroupKickView,
  GroupLeaveView,
  GroupMemberPage,
  GroupQueuePageView,
  GroupRoleView,
  GroupSettingsRequest,
  GroupSettingsView,
  GroupView,
  InvitePreview,
  InviteReceipt,
  InviteUserRequest,
  JoinBlockPage,
  JoinBlockView,
  JoinDecisionView,
  JoinOptions,
  JoinOutcome,
  JoinRequest,
  JoinRequestPage,
  LeavePreview,
  LeaveRequest,
  QueueCommandView,
  QueueDecisionRequest,
  QueuePostView,
  QueueRejectRequest,
  QueueVersionRequest,
  SetGroupRoleRequest,
} from './types'

const screenHandles = (error: ApiError) =>
  [400, 403, 404, 409, 429, 503].includes(error.status)

export function listGroups(cursor?: string | null): Promise<GroupDirectoryPage> {
  return apiFetch<GroupDirectoryPage>('/groups', { query: { cursor: cursor ?? undefined } })
}

export function createGroup(body: CreateGroupRequest): Promise<CreatedGroupView> {
  return apiFetch<CreatedGroupView>('/groups', {
    method: 'POST',
    body,
    handles: screenHandles,
  })
}

export function getGroup(groupId: number, cursor?: string | null): Promise<GroupView> {
  return apiFetch<GroupView>(`/groups/${groupId}`, {
    query: { cursor: cursor ?? undefined },
    handles: screenHandles,
  })
}

export function getGroupSettings(groupId: number): Promise<GroupSettingsView> {
  return apiFetch<GroupSettingsView>(`/groups/${groupId}/settings`, {
    handles: screenHandles,
  })
}

export function updateGroupSettings(
  groupId: number,
  body: GroupSettingsRequest,
): Promise<GroupSettingsView> {
  return apiFetch<GroupSettingsView>(`/groups/${groupId}/settings`, {
    method: 'PATCH',
    body,
    handles: screenHandles,
  })
}

export function deleteGroup(groupId: number): Promise<GroupDeletionView> {
  return apiFetch<GroupDeletionView>(`/groups/${groupId}`, {
    method: 'DELETE',
    handles: screenHandles,
  })
}

export function getJoinOptions(groupId: number): Promise<JoinOptions> {
  return apiFetch<JoinOptions>(`/groups/${groupId}/join-options`, {
    handles: screenHandles,
  })
}

export function joinGroup(groupId: number, body: JoinRequest = {}): Promise<JoinOutcome> {
  return apiFetch<JoinOutcome>(`/groups/${groupId}/join`, {
    method: 'POST',
    body,
    handles: screenHandles,
  })
}

export function withdrawJoinRequest(groupId: number, requestId: number): Promise<void> {
  return apiFetch<void>(`/groups/${groupId}/join-requests/${requestId}`, {
    method: 'DELETE',
    handles: screenHandles,
  })
}

export function getGroupInviteLink(groupId: number): Promise<GroupInviteLinkView> {
  return apiFetch<GroupInviteLinkView>(`/groups/${groupId}/invite-link`, {
    handles: screenHandles,
  })
}

export function getInvitePreview(code: string): Promise<InvitePreview> {
  return apiFetch<InvitePreview>(`/group-invites/${encodeURIComponent(code)}`, {
    handles: screenHandles,
  })
}

export function inviteToGroup(groupId: number, body: InviteUserRequest): Promise<InviteReceipt> {
  return apiFetch<InviteReceipt>(`/groups/${groupId}/invites`, {
    method: 'POST',
    body,
    handles: screenHandles,
  })
}

export function listGroupMembers(
  groupId: number,
  cursor?: string | null,
): Promise<GroupMemberPage> {
  return apiFetch<GroupMemberPage>(`/groups/${groupId}/members`, {
    query: { cursor: cursor ?? undefined },
    handles: screenHandles,
  })
}

export function listJoinRequests(
  groupId: number,
  cursor?: string | null,
): Promise<JoinRequestPage> {
  return apiFetch<JoinRequestPage>(`/groups/${groupId}/join-requests`, {
    query: { cursor: cursor ?? undefined },
    handles: screenHandles,
  })
}

export function approveJoinRequest(groupId: number, requestId: number): Promise<JoinDecisionView> {
  return apiFetch<JoinDecisionView>(`/groups/${groupId}/join-requests/${requestId}/approve`, {
    method: 'POST',
    handles: screenHandles,
  })
}

export function rejectJoinRequest(groupId: number, requestId: number): Promise<JoinDecisionView> {
  return apiFetch<JoinDecisionView>(`/groups/${groupId}/join-requests/${requestId}/reject`, {
    method: 'POST',
    handles: screenHandles,
  })
}

export function listGroupBlocks(groupId: number, cursor?: string | null): Promise<JoinBlockPage> {
  return apiFetch<JoinBlockPage>(`/groups/${groupId}/blocks`, {
    query: { cursor: cursor ?? undefined },
    handles: screenHandles,
  })
}

export function blockJoinUser(groupId: number, userId: number): Promise<JoinBlockView> {
  return apiFetch<JoinBlockView>(`/groups/${groupId}/blocks/${userId}`, {
    method: 'PUT',
    handles: screenHandles,
  })
}

export function unblockJoinUser(groupId: number, userId: number): Promise<JoinBlockView> {
  return apiFetch<JoinBlockView>(`/groups/${groupId}/blocks/${userId}`, {
    method: 'DELETE',
    handles: screenHandles,
  })
}

export function setGroupMemberRole(
  groupId: number,
  userId: number,
  body: SetGroupRoleRequest,
): Promise<GroupRoleView> {
  return apiFetch<GroupRoleView>(`/groups/${groupId}/members/${userId}/role`, {
    method: 'PUT',
    body,
    handles: screenHandles,
  })
}

export function kickGroupMember(groupId: number, userId: number): Promise<GroupKickView> {
  return apiFetch<GroupKickView>(`/groups/${groupId}/members/${userId}`, {
    method: 'DELETE',
    handles: screenHandles,
  })
}

export function getLeavePreview(groupId: number): Promise<LeavePreview> {
  return apiFetch<LeavePreview>(`/groups/${groupId}/leave-preview`, {
    handles: screenHandles,
  })
}

export function leaveGroup(groupId: number, body: LeaveRequest = {}): Promise<GroupLeaveView> {
  return apiFetch<GroupLeaveView>(`/groups/${groupId}/leave`, {
    method: 'POST',
    body,
    handles: screenHandles,
  })
}

export function listGroupQueue(
  groupId: number,
  cursor?: string | null,
): Promise<GroupQueuePageView> {
  return apiFetch<GroupQueuePageView>(`/groups/${groupId}/queue`, {
    query: { cursor: cursor ?? undefined },
    handles: screenHandles,
  })
}

export function openGroupQueuePost(
  groupId: number,
  postId: number,
  body: QueueVersionRequest,
): Promise<QueuePostView> {
  return apiFetch<QueuePostView>(`/groups/${groupId}/queue/${postId}/open`, {
    method: 'POST',
    body,
    handles: screenHandles,
  })
}

export function claimGroupPost(
  groupId: number,
  postId: number,
  body: QueueVersionRequest,
): Promise<QueueCommandView> {
  return apiFetch<QueueCommandView>(`/groups/${groupId}/queue/${postId}/claim`, {
    method: 'POST',
    body,
    handles: screenHandles,
  })
}

export function approveGroupPost(
  groupId: number,
  postId: number,
  body: QueueDecisionRequest,
): Promise<QueueCommandView> {
  return apiFetch<QueueCommandView>(`/groups/${groupId}/queue/${postId}/approve`, {
    method: 'POST',
    body,
    handles: screenHandles,
  })
}

export function rejectGroupPost(
  groupId: number,
  postId: number,
  body: QueueRejectRequest,
): Promise<QueueCommandView> {
  return apiFetch<QueueCommandView>(`/groups/${groupId}/queue/${postId}/reject`, {
    method: 'POST',
    body,
    handles: screenHandles,
  })
}

export function removeGroupContent(
  groupId: number,
  body: GroupContentRemovalRequest,
): Promise<GroupContentRemovalView> {
  return apiFetch<GroupContentRemovalView>(`/groups/${groupId}/content-removals`, {
    method: 'POST',
    body,
    handles: screenHandles,
  })
}

import type { PostDetailView, PublishState } from '@/features/post/types'

export type GroupPrivacy = 'PUBLIC' | 'PRIVATE'
export type GroupModState = 'NORMAL' | 'HIDDEN' | 'LOCKED'
export type GroupRole = 'OWNER' | 'GROUP_MOD' | 'MEMBER'
export type GroupJoinRequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN'

export type GroupAction =
  | 'JOIN'
  | 'WITHDRAW_JOIN'
  | 'POST'
  | 'INVITE'
  | 'MANAGE_MEMBERS'
  | 'MANAGE_REQUESTS'
  | 'MANAGE_BLOCKS'
  | 'MANAGE_QUEUE'
  | 'EDIT_SETTINGS'
  | 'DELETE_GROUP'
  | 'LEAVE'

export type GroupMemberAction = 'APPOINT_MOD' | 'DEMOTE_MOD' | 'KICK'

export interface PresentedUser {
  id: number
  displayName: string
  username: string | null
  avatarUrl: string | null
  profileUrl: string | null
}

export interface GroupCardView {
  id: number
  name: string
  description: string | null
  privacy: GroupPrivacy
  modState: GroupModState
  createdAt: string
  memberCount: number
  viewerRole: GroupRole | null
}

export interface GroupDirectoryPage {
  items: GroupCardView[]
  nextCursor: string | null
}

export interface CreateGroupRequest {
  name: string
  description?: string | null
  privacy: GroupPrivacy
  isPreApprovalOn?: boolean
  isAnonymousOn?: boolean
  joinQuestion?: string | null
}

export interface CreatedGroupView {
  id: number
  name: string
  description: string | null
  privacy: GroupPrivacy
  role: GroupRole
  joinedAt: string
  inviteLink: string
}

export interface GroupView {
  id: number
  name: string
  description: string | null
  privacy: GroupPrivacy
  modState: GroupModState
  isPreApprovalOn: boolean
  isAnonymousOn: boolean
  viewerRole: GroupRole | null
  posts: PostDetailView[]
  nextCursor: string | null
  allowedActions: GroupAction[]
}

export interface GroupSettingsView {
  id: number
  name: string
  description: string | null
  privacy: GroupPrivacy
  isPreApprovalOn: boolean
  isAnonymousOn: boolean
  joinQuestion: string | null
  acceptedCount: number
}

export interface GroupSettingsRequest {
  name: string
  description?: string | null
  privacy: GroupPrivacy
  isPreApprovalOn: boolean
  isAnonymousOn: boolean
  joinQuestion?: string | null
}

export interface GroupDeletionView {
  id: number
  isDeleted: boolean
}

export interface JoinOptions {
  groupId: number
  joinQuestion: string | null
  mode: string
  myState: string
  myRequestId: number | null
}

export interface JoinRequest {
  answer?: string | null
}

export interface JoinOutcome {
  state: string
  requestId: number | null
  membershipId: number | null
  joinedAt: string | null
}

export interface InvitePreview {
  name: string
  description: string | null
}

export interface GroupInviteLinkView {
  groupId: number
  inviteUrl: string
}

export interface InviteUserRequest {
  userId: number
}

export interface InviteReceipt {
  groupId: number
  recipientId: number
  sent: boolean
}

export interface GroupMemberView {
  memberId: number
  userId: number | null
  displayName: string
  username: string | null
  avatarUrl: string | null
  profileUrl: string | null
  role: GroupRole
  joinedAt: string
  modAppointedAt: string | null
  allowedActions: GroupMemberAction[]
}

export interface GroupMemberPage {
  items: GroupMemberView[]
  nextCursor: string | null
  viewerRole: GroupRole | null
}

export interface JoinRequestView {
  requestId: number
  requester: PresentedUser
  answer: string | null
  status: GroupJoinRequestStatus
}

export interface JoinRequestPage {
  items: JoinRequestView[]
  nextCursor: string | null
}

export interface JoinDecisionView {
  requestId: number
  status: GroupJoinRequestStatus
  membershipId: number | null
  joinedAt: string | null
}

export interface JoinBlockRow {
  blockId: number
  user: PresentedUser
}

export interface JoinBlockPage {
  items: JoinBlockRow[]
  nextCursor: string | null
}

export interface JoinBlockView {
  groupId: number
  userId: number
  blocked: boolean
}

export interface SetGroupRoleRequest {
  role: GroupRole
}

export interface GroupRoleView {
  memberId: number
  userId: number
  role: GroupRole
  joinedAt: string
  modAppointedAt: string | null
}

export interface GroupKickView {
  groupId: number
  userId: number
  membershipActive: boolean
}

export interface LeavePreview {
  groupId: number
  myRole: GroupRole
  requiresSuccessor: boolean
  requiresDeleteConfirmation: boolean
  candidates: GroupMemberView[]
}

export interface LeaveRequest {
  newOwnerId?: number | null
  confirmDelete?: boolean | null
}

export interface GroupLeaveView {
  groupId: number
  left: boolean
  groupDeleted: boolean
  newOwnerId: number | null
}

export interface HolderView {
  memberId: number
  displayName: string
  lastActionAt: string
  expiresAt: string
}

export interface QueuePostView {
  postId: number
  title: string | null
  content: string | null
  isAnonymous: boolean
  publishState: PublishState
  holder: HolderView | null
  reviewVersion: number
  holdVersion: number
  canDecide: boolean
  createdAt: string
}

export interface GroupQueuePageView {
  items: QueuePostView[]
  nextCursor: string | null
}

export interface QueueVersionRequest {
  reviewVersion: number
}

export interface QueueDecisionRequest {
  reviewVersion: number
  holdVersion: number
}

export interface QueueRejectRequest {
  reviewVersion: number
  holdVersion: number
  reason: string
}

export interface QueueCommandView {
  postId: number
  publishState: PublishState
  holder: HolderView | null
  reviewVersion: number
  holdVersion: number
}

export interface GroupContentRemovalRequest {
  targetType: 'POST' | 'COMMENT'
  targetId: number
}

export interface GroupContentRemovalView {
  groupId: number
  targetType: 'POST' | 'COMMENT'
  targetId: number
  isRemovedFromGroup: boolean
  changed: boolean
}

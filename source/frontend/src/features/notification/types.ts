export type NotificationEventType =
  | 'PASSWORD_CHANGED'
  | 'GOOGLE_LINKED'
  | 'NEW_FOLLOWER'
  | 'FOLLOWED_USER_NEW_POST'
  | 'POST_PUBLISHED'
  | 'POST_REJECTED'
  | 'POST_HIDDEN'
  | 'POLL_ENDED'
  | 'POST_UPVOTED'
  | 'COMMENT_UPVOTED'
  | 'NEW_COMMENT'
  | 'REPLY'
  | 'MENTION'
  | 'COMMENT_HIDDEN'
  | 'REPORT_RESULT'
  | 'WARNING_ISSUED'
  | 'BANNED'
  | 'UNBANNED'
  | 'BAN_APPEAL_CONCLUDED'
  | 'POST_APPEAL_CONCLUDED'
  | 'WARNING_APPEAL_CONCLUDED'
  | 'GROUP_INVITED'
  | 'GROUP_JOIN_REQUESTED'
  | 'GROUP_JOIN_APPROVED'
  | 'GROUP_MOD_APPOINTED'
  | 'GROUP_KICKED'
  | 'GROUP_OWNER_TRANSFERRED'
  | 'GROUP_CONTENT_REMOVED'
  | 'BADGE_EARNED'
  | 'WEEKLY_STAR_EARNED'
  | 'MOD_PROPOSAL'
  | 'ADMIN_PROPOSAL'

export interface PublicActorView {
  userId: number
  displayName: string
  avatarUrl: string | null
  deleted: boolean
  deactivated: boolean
}

export interface ProposalPresentationView {
  id: number
  state: 'open' | 'answered' | 'expired' | 'superseded' | 'invalid'
  choice: string | null
  canRespond: boolean
}

export interface NotificationView {
  id: number
  eventType: NotificationEventType
  isRead: boolean
  occurredAt: string
  lastUpdatedAt: string
  actor: PublicActorView | null
  text: string
  proposal: ProposalPresentationView | null
  canAppeal: boolean
  targetKind: string
}

export interface NotificationPageView {
  items: NotificationView[]
  nextCursor: string | null
  unreadCount: number
}

export interface UnreadCountView {
  count: number
}

export interface ReadReceipt {
  notificationId: number
  isRead: boolean
  unreadCount: number
}

export interface ReadAllReceipt {
  changedCount: number
  unreadCount: number
}

export interface NotificationTarget {
  mode: 'NORMAL' | 'OWNER_REVIEW'
  url: string
}

export interface ChatUnreadView {
  unreadConversations: number
}

export interface ChatPopupView {
  conversationId: number
  messageId: number
  senderName: string
  avatarUrl?: string | null
  preview: string
  unreadConversations?: number
}

export interface MuteStateView {
  targetId: number | null
  muted: boolean
  allChatMuted?: boolean
}

export interface GlobalChatMuteRequest {
  allChatMuted: boolean
}

/** Kiểu nhận/gửi với backend chat (ARCH-001 §5.14; record DTO của `vn.ishare.chat`). */

export type ConversationType = 'DIRECT' | 'GROUP'
export type ConversationMemberStatus = 'ACTIVE' | 'LEFT' | 'REMOVED'
export type AccountStatus = 'ACTIVE' | 'DEACTIVATED' | 'DELETED' | 'BANNED'
export type SenderState = 'active' | 'deleted' | 'deactivated'

/** Một dòng hộp thư (`ConversationView`). `lastMessage` null khi tin cuối đã thu hồi hoặc nhóm chưa có tin. */
export interface ConversationSummary {
  id: number
  type: ConversationType
  name: string
  avatarUrl: string | null
  lastMessage: string | null
  lastMessageRecalled: boolean
  lastMessageMine: boolean
  lastMessageAt: string | null
  unread: boolean
  muted: boolean
}

/** Đầu cuộc trò chuyện (`ConversationDetailView`). */
export interface ConversationDetail {
  id: number
  type: ConversationType
  name: string
  memberCount: number | null
  memberStatus: ConversationMemberStatus
  partnerStatus: AccountStatus | null
  readOnly: boolean
  leftAt: string | null
  partnerId: number | null
  username: string | null
  avatarUrl: string | null
}

/** Người đã xem tin mới nhất (`ChatPerson` của backend; tránh trùng tên `ChatPerson` của UI Kit). */
export interface ReaderView {
  userId: number
  displayName: string
  avatarUrl: string | null
}

export interface ReceiptView {
  status: 'SENT' | 'SEEN'
  readers: ReaderView[]
}

/** Một tin nhắn (`MessageView`). `content` null khi đã thu hồi; `receipt` chỉ ở tin mới nhất. */
export interface MessageView {
  id: number
  conversationId: number
  senderId: number
  senderDisplayName: string
  senderAvatarUrl: string | null
  senderState: SenderState
  content: string | null
  sentAt: string
  recalled: boolean
  receipt: ReceiptView | null
}

/** Sự kiện SSE `chat.read`. */
export interface ChatReadEvent {
  conversationId: number
  userId: number
  lastReadMessageId: number
}

export interface ConversationRef {
  id: number
}

export interface UserSuggestion {
  userId: number
  username: string
  displayName: string
  avatarUrl: string | null
}

export interface SuggestResult {
  users: UserSuggestion[]
}

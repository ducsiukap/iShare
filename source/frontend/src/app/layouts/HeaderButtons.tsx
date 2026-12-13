import { ChatUnreadBadge } from '@/features/notification/components/ChatUnreadBadge'
import { NotificationBellPopover } from '@/features/notification/components/NotificationBellPopover'

/** Nút chuông trên thanh trên cùng (SCR-M07-01). */
export function NotificationButton() {
  return <NotificationBellPopover />
}

/** Nút Tin nhắn; cập nhật số cuộc trò chuyện chưa đọc theo SSE (SCR-M07-03). */
export function MessagesButton() {
  return <ChatUnreadBadge />
}

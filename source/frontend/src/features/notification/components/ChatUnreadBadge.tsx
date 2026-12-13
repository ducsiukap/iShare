import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { IconButton } from '@/shared/ui'
import { useNotificationSse } from '../hooks/useNotificationSse'

/** SCR-M07-03: Nút Tin nhắn kèm huy hiệu số cuộc trò chuyện chưa đọc theo SSE. */
export function ChatUnreadBadge() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { unreadConversations } = useNotificationSse()

  const label = unreadConversations
    ? t('header.messagesUnread', { count: unreadConversations })
    : t('header.messages')

  return (
    <IconButton
      icon="forum"
      label={label}
      badge={unreadConversations}
      onClick={() => navigate('/messages')}
    />
  )
}

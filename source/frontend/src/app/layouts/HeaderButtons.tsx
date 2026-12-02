import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { useSseEvent } from '@/shared/sse'
import { IconButton } from '@/shared/ui'

/**
 * Nút chuông trên thanh trên cùng. Bản của base: số chưa đọc theo SSE `notification.unread-count`, bấm mở trang
 * Thông báo. Feature `notification` thay bằng nút mở ngăn thông báo (SCR-M07-01).
 */
export function NotificationButton() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const [count, setCount] = useState(0)
  useSseEvent<{ count: number }>('notification.unread-count', (data) => setCount(data.count))
  return (
    <IconButton
      icon="notifications"
      label={count ? t('header.notificationsUnread', { count }) : t('header.notifications')}
      badge={count}
      onClick={() => navigate('/notifications')}
    />
  )
}

/** Nút Tin nhắn; feature `chat` cập nhật số cuộc trò chuyện chưa đọc (SCR-M07-03). */
export function MessagesButton() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  return <IconButton icon="forum" label={t('header.messages')} onClick={() => navigate('/messages')} />
}

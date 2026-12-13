import { NewMessagePopup } from '@/shared/ui'
import { useNotificationSse } from '../hooks/useNotificationSse'

/** SCR-M07-03: Popup tin nhắn mới góc dưới phải (tự ẩn sau 5s, không cướp focus). */
export function NewMessagePopupHost() {
  const { popup, dismissPopup } = useNotificationSse()

  if (!popup) return null

  return (
    <NewMessagePopup
      senderName={popup.senderName}
      avatarUrl={popup.avatarUrl}
      preview={popup.preview}
      href={`/messages/${popup.conversationId}`}
      onDismiss={dismissPopup}
    />
  )
}

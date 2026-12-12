import { useTranslation } from 'react-i18next'
import { UserPage } from '@/app/layouts/UserPage'
import { EmptyState } from '@/shared/ui'
import { ConversationList } from '../components/ConversationList'

/** SCR-M16-01 — /messages. Hộp thư ở cột giữa; bên phải mời chọn một cuộc trò chuyện. */
export default function MessagesPage() {
  const { t } = useTranslation()
  return (
    <UserPage variant="chat" inbox={<ConversationList />}>
      <div className="is-feed app-chat-pane">
        <EmptyState icon="forum" headingLevel={2} title={t('chat.pick')} />
      </div>
    </UserPage>
  )
}

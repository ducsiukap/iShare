import { useParams } from 'react-router'
import { UserPage } from '@/app/layouts/UserPage'
import { ErrorState } from '@/shared/ui'
import { ChatThread } from '../components/ChatThread'
import { ConversationList } from '../components/ConversationList'

/** SCR-M16-02 — /messages/:id. Hộp thư bên trái, cuộc trò chuyện bên phải. */
export default function ConversationPage() {
  const { id } = useParams()
  const conversationId = Number(id)
  const valid = Number.isSafeInteger(conversationId) && conversationId > 0
  return (
    <UserPage variant="chat" inbox={<ConversationList activeId={valid ? conversationId : null} />}>
      {valid ? <ChatThread key={conversationId} id={conversationId} /> : <ErrorState kind="not-found" />}
    </UserPage>
  )
}

import { useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { useSession } from '@/shared/auth'
import { useSseEvent } from '@/shared/sse'
import { Button, ConversationItem, EmptyState, ErrorState, LoadMore, Skeleton } from '@/shared/ui'
import { chatKeys, useInbox } from '../api'
import { applyIncoming, type InboxPages } from '../model'
import type { MessageView } from '../types'
import { PeopleSearch } from './PeopleSearch'

const LOADING_ROWS = 4

/** Cột hộp thư (SCR-M16-01): cuộc mới nhất trước, dấu chấm cho cuộc chưa đọc, tìm người để nhắn. */
export function ConversationList({ activeId = null }: { activeId?: number | null }) {
  const { t } = useTranslation()
  const qc = useQueryClient()
  const viewerId = useSession().user?.id
  const inbox = useInbox()

  // Tin mới của bất kỳ cuộc nào: đưa cuộc đó lên đầu, hoặc tải lại hộp thư nếu là cuộc mới.
  useSseEvent<MessageView>('chat.message', (message) => {
    if (viewerId === undefined) return
    let missing = false
    qc.setQueryData<InboxPages>(chatKeys.inbox, (data) => {
      const result = applyIncoming(data, message, { viewerId, activeId })
      missing = result.missing
      return result.data
    })
    if (missing) void qc.invalidateQueries({ queryKey: chatKeys.inbox })
  })

  const items = inbox.data?.pages.flatMap((page) => page.items) ?? []

  let body
  if (inbox.isPending) {
    body = (
      <div className="is-col app-chat-pad" aria-busy="true">
        <span className="is-sr">{t('chat.inbox.loading')}</span>
        {Array.from({ length: LOADING_ROWS }, (_, i) => (
          <div key={i} className="is-row" aria-hidden="true">
            <Skeleton variant="avatar" />
            <Skeleton width="60%" />
          </div>
        ))}
      </div>
    )
  } else if (inbox.isError) {
    body = (
      <div className="app-chat-pad">
        <ErrorState
          kind="error"
          description={t('chat.inbox.error')}
          actions={<Button variant="text-primary" onClick={() => void inbox.refetch()}>{t('ui.error.retry')}</Button>}
        />
      </div>
    )
  } else if (items.length === 0) {
    body = (
      <div className="app-chat-pad">
        <EmptyState icon="chat_bubble" headingLevel={2} title={t('chat.inbox.emptyTitle')} description={t('chat.inbox.emptyText')} />
      </div>
    )
  } else {
    body = (
      <>
        <nav className="is-list app-chat-list" aria-label={t('chat.inbox.label')}>
          {items.map((c) => (
            <ConversationItem
              key={c.id}
              href={`/messages/${c.id}`}
              name={c.name}
              avatarUrl={c.avatarUrl}
              lastMessage={c.lastMessage ? (c.lastMessageMine ? t('chat.mine', { text: c.lastMessage }) : c.lastMessage) : null}
              lastRecalled={c.lastMessageRecalled}
              time={c.lastMessageAt}
              unread={c.unread}
              muted={c.muted}
              current={c.id === activeId}
            />
          ))}
        </nav>
        <LoadMore
          label={t('chat.inbox.more')}
          loading={inbox.isFetchingNextPage}
          done={!inbox.hasNextPage}
          onLoadMore={() => void inbox.fetchNextPage()}
        />
      </>
    )
  }

  return (
    <section className="app-chat-inbox" aria-label={t('chat.inbox.label')}>
      <div className="app-chat-head">
        <h1 className="is-label">{t('chat.inbox.title')}</h1>
      </div>
      <PeopleSearch />
      {body}
    </section>
  )
}

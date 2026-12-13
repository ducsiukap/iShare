import { useTranslation } from 'react-i18next'
import { UserPage } from '@/app/layouts/UserPage'
import { useSseEvent } from '@/shared/sse'
import {
  Button,
  EmptyState,
  InlineAlert,
  NotificationItem,
  PageHeader,
  SectionCard,
  Skeleton,
} from '@/shared/ui'
import { useNotifications } from '../hooks/useNotifications'

/** SCR-M07-02 — /notifications: danh sách thông báo 20 mục/lần, đánh dấu tất cả và xử lý đề xuất vai trò. */
export default function NotificationsPage() {
  const { t } = useTranslation()
  const {
    items,
    nextCursor,
    unreadCount,
    loading,
    loadingMore,
    pendingAction,
    busyProposalId,
    error,
    refresh,
    loadMore,
    selectNotification,
    markAllRead,
    respondProposal,
  } = useNotifications({ surface: 'page' })

  useSseEvent('notification.created', () => void refresh())
  useSseEvent('notification.unread-count', () => void refresh())

  return (
    <UserPage variant="two">
      <PageHeader
        title={t('notification.page.title')}
        actions={
          <Button
            variant="text-primary"
            disabled={pendingAction || unreadCount === 0}
            onClick={() => void markAllRead()}
          >
            {t('notification.bell.markAllRead')}
          </Button>
        }
      />

      {error ? (
        <InlineAlert
          tone="danger"
          title={error}
          actions={
            <Button size="sm" onClick={() => void refresh()}>
              {t('notification.page.retry')}
            </Button>
          }
        />
      ) : null}

      <SectionCard>
        {loading && items.length === 0 ? (
          <div className="is-col app-gap-2">
            <Skeleton variant="line" width="95%" />
            <Skeleton variant="line" width="80%" />
            <Skeleton variant="line" width="90%" />
          </div>
        ) : items.length === 0 ? (
          <EmptyState
            icon="notifications"
            title={t('notification.empty.title')}
            description={t('notification.empty.description')}
            headingLevel={2}
          />
        ) : (
          <div className="is-col">
            {items.map((n) => (
              <NotificationItem
                key={n.id}
                actor={n.actor ? { name: n.actor.displayName, avatarUrl: n.actor.avatarUrl } : null}
                text={n.text}
                time={n.occurredAt}
                unread={!n.isRead}
                onSelect={() => void selectNotification(n.id)}
                proposal={
                  n.proposal
                    ? {
                        state: n.proposal.state,
                        answer:
                          n.proposal.choice === 'accepted'
                            ? 'accepted'
                            : n.proposal.choice === 'rejected'
                              ? 'rejected'
                              : undefined,
                        busy: busyProposalId === n.proposal.id,
                        onAccept: () => void respondProposal(n.proposal!, 'accept'),
                        onReject: () => void respondProposal(n.proposal!, 'decline'),
                      }
                    : null
                }
              />
            ))}
            {nextCursor ? (
              <div className="is-row app-justify-center app-pad-2">
                <Button variant="ghost" busy={loadingMore} onClick={() => void loadMore()}>
                  {t('notification.page.loadMore')}
                </Button>
              </div>
            ) : null}
          </div>
        )}
      </SectionCard>
    </UserPage>
  )
}

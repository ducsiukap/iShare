import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useSseEvent } from '@/shared/sse'
import { Button, EmptyState, IconButton, Link, NotificationItem, Popover, Skeleton } from '@/shared/ui'
import { useNotifications } from '../hooks/useNotifications'
import type { NotificationView } from '../types'

function mapProposalProp(
  n: NotificationView,
  busyProposalId: number | null,
  onRespond: (p: NonNullable<NotificationView['proposal']>, choice: 'accept' | 'decline') => void,
) {
  if (!n.proposal) return null
  const p = n.proposal
  return {
    state: p.state,
    answer: p.choice === 'accepted' ? ('accepted' as const) : p.choice === 'rejected' ? ('rejected' as const) : undefined,
    busy: busyProposalId === p.id,
    onAccept: () => onRespond(p, 'accept'),
    onReject: () => onRespond(p, 'decline'),
  }
}

/** SCR-M07-01: Nút chuông và ngăn 10 thông báo gần nhất. */
export function NotificationBellPopover() {
  const { t } = useTranslation()
  const [open, setOpen] = useState(false)
  const {
    items,
    unreadCount,
    loading,
    pendingAction,
    busyProposalId,
    refresh,
    refreshUnreadCount,
    selectNotification,
    markAllRead,
    respondProposal,
  } = useNotifications({ surface: 'bell', enabled: open })

  useSseEvent<{ unreadCount?: number; count?: number }>('notification.unread-count', () => {
    void refreshUnreadCount()
    if (open) void refresh()
  })

  useSseEvent('notification.created', () => {
    void refreshUnreadCount()
    if (open) void refresh()
  })

  const effectiveBadge = unreadCount

  return (
    <Popover
      open={open}
      onOpenChange={setOpen}
      width="420px"
      title={t('notification.bell.title')}
      headAction={
        <Button
          variant="text-primary"
          size="sm"
          disabled={pendingAction || effectiveBadge === 0}
          onClick={() => void markAllRead()}
        >
          {t('notification.bell.markAllRead')}
        </Button>
      }
      footer={<Link href="/notifications" onClick={() => setOpen(false)}>{t('notification.bell.viewAll')}</Link>}
      trigger={
        <IconButton
          icon="notifications"
          label={effectiveBadge ? t('header.notificationsUnread', { count: effectiveBadge }) : t('header.notifications')}
          badge={effectiveBadge}
        />
      }
    >
      {loading && items.length === 0 ? (
        <div className="is-col app-gap-2 app-pad-2">
          <Skeleton variant="line" width="90%" />
          <Skeleton variant="line" width="75%" />
          <Skeleton variant="line" width="85%" />
        </div>
      ) : items.length === 0 ? (
        <EmptyState
          icon="notifications"
          title={t('notification.empty.title')}
          description={t('notification.empty.description')}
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
              onSelect={() => {
                setOpen(false)
                void selectNotification(n.id)
              }}
              proposal={mapProposalProp(n, busyProposalId, (p, c) => void respondProposal(p, c))}
            />
          ))}
        </div>
      )}
    </Popover>
  )
}

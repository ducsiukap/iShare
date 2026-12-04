import { useTranslation } from 'react-i18next'
import { cx, dayKey, formatDate, formatTime } from '@/shared/format'
import { Avatar } from './Avatar'
import { Counter } from './Counter'
import { Icon } from './Icon'
import { Anchor } from './Link'

export interface ConversationItemProps {
  href: string
  /** Tên người (1-1) hoặc tên nhóm chat. */
  name: string
  avatarUrl?: string | null
  /** Tin gần nhất, đã ghép "Bạn: …" khi là tin của mình. */
  lastMessage?: string | null
  /** Thời điểm tin gần nhất (ISO). */
  time?: string | null
  unread?: number
  current?: boolean
  /** Đã tắt popup cuộc này. */
  muted?: boolean
}

/** Giờ nếu hôm nay, "Hôm qua", còn lại dd/mm/yyyy (như artboard Hộp thư). */
function shortTime(iso: string, yesterday: string): string {
  const today = dayKey(new Date().toISOString())
  if (dayKey(iso) === today) return formatTime(iso)
  if (dayKey(iso) === dayKey(new Date(Date.now() - 86_400_000).toISOString())) return yesterday
  return formatDate(iso)
}

/** ConversationItem (UI-KIT 4.6): một dòng trong hộp thư Chat (SCR-M16-01). */
export function ConversationItem({ href, name, avatarUrl, lastMessage, time, unread = 0, current = false, muted = false }: ConversationItemProps) {
  const { t } = useTranslation()
  return (
    <Anchor className={cx('is-convo', unread > 0 && 'is-convo--unread')} href={href} aria-current={current ? 'true' : undefined}>
      <Avatar name={name} src={avatarUrl} />
      <span className="is-convo__main">
        <span className="is-convo__name">{name}</span>
        {lastMessage ? <span className="is-convo__last">{lastMessage}</span> : null}
      </span>
      <span className="is-convo__end">
        {time ? <span>{shortTime(time, t('common.time.yesterday'))}</span> : null}
        <Counter value={unread} label={t('ui.chat.unread', { count: unread })} />
        {muted ? (
          <span role="img" aria-label={t('ui.chat.muted')}>
            <Icon name="notifications_off" size="xs" />
          </span>
        ) : null}
      </span>
    </Anchor>
  )
}

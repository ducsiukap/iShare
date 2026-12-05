import { useTranslation } from 'react-i18next'
import { cx, dayKey, formatDate, formatTime } from '@/shared/format'
import { Avatar } from './Avatar'
import { UnreadDot } from './Counter'
import { Icon } from './Icon'
import { Anchor } from './Link'

export interface ConversationItemProps {
  href: string
  /** Tên người (1-1) hoặc tên nhóm chat. */
  name: string
  avatarUrl?: string | null
  /** Tin gần nhất, đã ghép "Bạn: …" khi là tin của mình. */
  lastMessage?: string | null
  /** Tin gần nhất đã thu hồi: "Tin nhắn đã bị thu hồi". */
  lastRecalled?: boolean
  /** Thời điểm tin gần nhất (ISO). */
  time?: string | null
  /** Có tin chưa đọc: dấu chấm và chữ đậm, không có số (FR-M16-03.06, DEC-220). */
  unread?: boolean
  current?: boolean
  /** Đã bật "Tắt thông báo cuộc trò chuyện này". */
  muted?: boolean
}

/** Giờ nếu hôm nay, "Hôm qua", còn lại dd/mm/yyyy (như artboard Hộp thư). */
function shortTime(iso: string, yesterday: string): string {
  const today = dayKey(new Date().toISOString())
  if (dayKey(iso) === today) return formatTime(iso)
  if (dayKey(iso) === dayKey(new Date(Date.now() - 86_400_000).toISOString())) return yesterday
  return formatDate(iso)
}

/**
 * ConversationItem (UI-KIT 4.6): một dòng trong hộp thư Chat (SCR-M16-01). Trò chuyện 1-1 chưa có tin nào không có
 * dòng (FR-M16-03.07) — trang lọc trước khi dựng.
 */
export function ConversationItem({ href, name, avatarUrl, lastMessage, lastRecalled = false, time, unread = false, current = false, muted = false }: ConversationItemProps) {
  const { t } = useTranslation()
  return (
    <Anchor className={cx('is-convo', unread && 'is-convo--unread')} href={href} aria-current={current ? 'true' : undefined}>
      <Avatar name={name} src={avatarUrl} />
      <span className="is-convo__main">
        <span className="is-convo__name">{name}</span>
        {lastRecalled ? (
          <span className="is-convo__last">{t('ui.chat.recalled')}</span>
        ) : lastMessage ? (
          <span className="is-convo__last">{lastMessage}</span>
        ) : null}
      </span>
      <span className="is-convo__end">
        {time ? <span>{shortTime(time, t('common.time.yesterday'))}</span> : null}
        {unread ? <UnreadDot label={t('ui.chat.unread')} /> : null}
        {muted ? (
          <span role="img" aria-label={t('ui.chat.muted')}>
            <Icon name="notifications_off" size="xs" />
          </span>
        ) : null}
      </span>
    </Anchor>
  )
}

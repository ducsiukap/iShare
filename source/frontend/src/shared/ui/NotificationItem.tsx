import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { cx, formatRelative } from '@/shared/format'
import { Avatar } from './Avatar'
import { UnreadDot } from './Counter'
import { Icon, type IconName } from './Icon'
import { Anchor } from './Link'

export interface NotificationItemProps {
  /** Người gây sự kiện; `null` khi là thông báo hệ thống (dùng `icon`). */
  actor?: { name: string; avatarUrl?: string | null } | null
  /** Icon thông báo hệ thống (huy hiệu, đề xuất vai trò, bài bị ẩn…). */
  icon?: IconName
  /** Nội dung đã dịch, tên in đậm bằng `<b>`. */
  text: ReactNode
  /** Thời điểm (ISO). */
  time: string
  /** Đích khi bấm. */
  href?: string
  unread?: boolean
  /** Nút trong dòng (Chấp nhận/Từ chối, Khiếu nại) — dòng có nút không là liên kết. */
  actions?: ReactNode
  /** "Đã hết hạn" (đề xuất vai trò quá hạn). */
  expired?: boolean
}

/** NotificationItem (UI-KIT 4.6): một thông báo trong ngăn chuông (SCR-M07-01) và trang Thông báo (SCR-M07-02). */
export function NotificationItem({ actor, icon = 'notifications', text, time, href, unread = false, actions, expired = false }: NotificationItemProps) {
  const { t } = useTranslation()
  const classes = cx('is-noti', unread && 'is-noti--unread')
  const body = (
    <>
      {actor ? (
        <Avatar name={actor.name} src={actor.avatarUrl} />
      ) : (
        <span className="is-noti__ic" aria-hidden="true">
          <Icon name={icon} size="sm" />
        </span>
      )}
      <span>
        <p className="is-noti__text">{text}</p>
        <span className="is-noti__time">
          {formatRelative(time)}
          {expired ? ` · ${t('ui.notification.expired')}` : null}
        </span>
        {actions && !expired ? <div className="is-noti__acts">{actions}</div> : null}
      </span>
      {unread ? <UnreadDot label={t('ui.notification.unread')} /> : <span />}
    </>
  )
  if (href && !actions) {
    return (
      <Anchor className={classes} href={href}>
        {body}
      </Anchor>
    )
  }
  return <div className={classes}>{body}</div>
}

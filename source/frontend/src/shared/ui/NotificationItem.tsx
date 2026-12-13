import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { cx, formatRelative } from '@/shared/format'
import { Avatar } from './Avatar'
import { Button } from './Button'
import { UnreadDot } from './Counter'
import { Icon, type IconName } from './Icon'
import { Anchor } from './Link'
import { StatusLabel } from './StatusLabel'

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
  /** Handler bấm dòng thông báo (đánh dấu đã đọc rồi điều hướng). */
  onSelect?: () => void
  unread?: boolean
  /** Nút trong dòng (Khiếu nại…) — dòng có nút không là liên kết. */
  actions?: ReactNode
  /** Đề xuất làm Mod/Admin (SCR-M07-01, SCR-M07-02; H47, quyết định 2026-12-05 #1). */
  proposal?: RoleProposal | null
}

/**
 * open: Chấp nhận / Từ chối; answered: chỉ còn nhãn lựa chọn; superseded: không nút, không nhãn; expired: nhãn
 * "Đã hết hạn" (trang hiện câu "Đề xuất này đã hết hạn"); invalid: hai nút tắt (trang hiện "Đề xuất không còn hiệu lực").
 */
export type ProposalState = 'open' | 'answered' | 'superseded' | 'expired' | 'invalid'

export interface RoleProposal {
  state: ProposalState
  /** Lựa chọn đã gửi khi `answered`. */
  answer?: 'accepted' | 'rejected'
  onAccept?: () => void
  onReject?: () => void
  busy?: boolean
}

function ProposalActions({ proposal }: { proposal: RoleProposal }) {
  const { t } = useTranslation()
  switch (proposal.state) {
    case 'superseded':
      return null
    case 'answered':
      return proposal.answer === 'accepted' ? (
        <StatusLabel tone="success">{t('ui.notification.accepted')}</StatusLabel>
      ) : (
        <StatusLabel>{t('ui.notification.rejected')}</StatusLabel>
      )
    case 'expired':
      return (
        <>
          <StatusLabel>{t('ui.notification.expired')}</StatusLabel>
          <span className="is-small is-muted">{t('ui.notification.expiredHint')}</span>
        </>
      )
    default: {
      const off = proposal.state === 'invalid'
      return (
        <>
          <Button variant="primary" size="sm" disabled={off} busy={proposal.busy} onClick={proposal.onAccept}>
            {t('ui.notification.accept')}
          </Button>
          <Button size="sm" disabled={off} onClick={proposal.onReject}>
            {t('ui.notification.reject')}
          </Button>
          {off ? <span className="is-small is-muted">{t('ui.notification.invalidHint')}</span> : null}
        </>
      )
    }
  }
}

/** NotificationItem (UI-KIT 4.6): một thông báo trong ngăn chuông (SCR-M07-01) và trang Thông báo (SCR-M07-02). */
export function NotificationItem({ actor, icon = 'notifications', text, time, href, onSelect, unread = false, actions, proposal = null }: NotificationItemProps) {
  const { t } = useTranslation()
  const classes = cx('is-noti', unread && 'is-noti--unread')
  const proposalActs = proposal && proposal.state !== 'superseded' ? <ProposalActions proposal={proposal} /> : null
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
        <span className="is-noti__time">{formatRelative(time)}</span>
        {proposalActs ? (
          <div className="is-noti__acts" onClick={(e) => e.stopPropagation()}>
            {proposalActs}
          </div>
        ) : null}
        {actions ? (
          <div className="is-noti__acts" onClick={(e) => e.stopPropagation()}>
            {actions}
          </div>
        ) : null}
      </span>
      {unread ? <UnreadDot label={t('ui.notification.unread')} /> : <span />}
    </>
  )
  if (href && !actions && !proposalActs && !onSelect) {
    return (
      <Anchor className={classes} href={href}>
        {body}
      </Anchor>
    )
  }
  if (onSelect && !actions && !proposalActs) {
    return (
      <button type="button" className={classes} onClick={onSelect}>
        {body}
      </button>
    )
  }
  return (
    <div className={classes} onClick={onSelect}>
      {body}
    </div>
  )
}

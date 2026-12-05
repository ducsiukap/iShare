import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { cx, formatTime } from '@/shared/format'
import { Avatar } from './Avatar'
import { Button } from './Button'

export interface ChatPerson {
  name: string
  avatarUrl?: string | null
}

/** Trạng thái tài khoản người gửi (FR-M16-04.07, .11, .12): đang bị ban hiện như tài khoản thường. */
export type SenderState = 'active' | 'deleted' | 'deactivated'

export interface MessageBubbleProps {
  /** Nội dung chữ (chat chỉ có văn bản). */
  text: string
  /** Thời điểm gửi (ISO). */
  time: string
  /** Tin của mình (`--out`). */
  mine?: boolean
  /** Người gửi — tin của người khác. */
  sender?: ChatPerson
  /** deleted: "[Người dùng đã xóa]"; deactivated: "Tài khoản tạm thời vô hiệu hoá", avatar mặc định. */
  senderState?: SenderState
  /** Nhóm chat: tên người gửi ở tin đầu chuỗi. */
  showSender?: boolean
  /** "Tin nhắn đã bị thu hồi", khung nét đứt. */
  recalled?: boolean
  /**
   * Chỉ ở tin mới nhất của cuộc trò chuyện: `'sent'` — "Đã gửi" khi chưa ai khác người gửi đọc tới; danh sách — avatar
   * người đã đọc (trừ người gửi và người xem), gộp khi nhiều (FR-M16-07.06–.08). Tin cũ hơn: `null`.
   */
  receipt?: 'sent' | ChatPerson[] | null
  /** Menu "…" của tin: Thu hồi trong 5 phút; quá hạn thì mục tắt kèm dòng giải thích (FR-M16-06.01–.06). */
  menu?: ReactNode
}

/** Số avatar người đã đọc hiện ra trước khi gộp thành "+N". */
const MAX_READERS = 3

function Receipt({ receipt }: { receipt: 'sent' | ChatPerson[] }) {
  const { t } = useTranslation()
  if (receipt === 'sent') return <> · {t('ui.chat.sent')}</>
  if (receipt.length === 0) return null
  const shown = receipt.slice(0, MAX_READERS)
  const more = receipt.length - shown.length
  return (
    <>
      {' · '}
      <span className="is-row app-readers" role="img" aria-label={t('ui.chat.readBy', { names: receipt.map((r) => r.name).join(', ') })}>
        {shown.map((r, i) => (
          <Avatar key={i} name={r.name} src={r.avatarUrl} size="sm" />
        ))}
        {more > 0 ? <span aria-hidden="true">+{more}</span> : null}
      </span>
    </>
  )
}

/** MessageBubble (UI-KIT 4.6): một tin trong cuộc trò chuyện (SCR-M16-02). Không có tin hệ thống. */
export function MessageBubble({ text, time, mine = false, sender, senderState = 'active', showSender = false, recalled = false, receipt = null, menu }: MessageBubbleProps) {
  const { t } = useTranslation()
  const senderName = senderState === 'deleted' ? t('ui.user.deleted') : senderState === 'deactivated' ? t('ui.user.deactivated') : sender?.name
  return (
    <div className={cx('is-msg', mine && 'is-msg--out', recalled && 'is-msg--recalled')}>
      {!mine && sender ? senderState === 'active' ? <Avatar name={sender.name} src={sender.avatarUrl} size="sm" /> : <Avatar deleted size="sm" /> : null}
      <div className="is-msg__col">
        {!mine && showSender && senderName ? <span className="is-msg__who">{senderName}</span> : null}
        <div className="is-bubble">{recalled ? t('ui.chat.recalled') : text}</div>
        <span className="is-msg__meta">
          {formatTime(time)}
          {receipt ? <Receipt receipt={receipt} /> : null}
        </span>
      </div>
      {menu}
    </div>
  )
}

/** Vùng tin nhắn: `role="log"` + `aria-live="polite"`. */
export function MessageList({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="is-msgs" role="log" aria-live="polite" aria-label={label}>
      {children}
    </div>
  )
}

/** Dòng ngăn ngày ("Hôm nay", "08/11/2026"). */
export function DateSeparator({ children }: { children: ReactNode }) {
  return <div className="is-datesep">{children}</div>
}

/** Nút "Tin mới" khi đang cuộn lên trên. */
export function JumpToLatest({ onClick }: { onClick: () => void }) {
  const { t } = useTranslation()
  return (
    <div className="is-jump">
      <Button size="sm" icon="arrow_downward" onClick={onClick}>
        {t('ui.chat.jump')}
      </Button>
    </div>
  )
}

import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { cx, formatTime } from '@/shared/format'
import { Avatar } from './Avatar'
import { Button } from './Button'

export interface MessageBubbleProps {
  /** Nội dung chữ (chat chỉ có văn bản). */
  text: string
  /** Thời điểm gửi (ISO). */
  time: string
  /** Tin của mình (`--out`). */
  mine?: boolean
  /** Người gửi — tin của người khác. */
  sender?: { name: string; avatarUrl?: string | null }
  /** Nhóm chat: tên người gửi ở tin đầu chuỗi. */
  showSender?: boolean
  /** "Tin nhắn đã được thu hồi", khung nét đứt. */
  recalled?: boolean
  /** "Đã xem" dưới tin mới nhất của mình. */
  seen?: boolean
  /** Menu "…" của tin (thu hồi, báo cáo). */
  menu?: ReactNode
}

/** MessageBubble (UI-KIT 4.6): một tin trong cuộc trò chuyện (SCR-M16-02). */
export function MessageBubble({ text, time, mine = false, sender, showSender = false, recalled = false, seen = false, menu }: MessageBubbleProps) {
  const { t } = useTranslation()
  return (
    <div className={cx('is-msg', mine && 'is-msg--out', recalled && 'is-msg--recalled')}>
      {!mine && sender ? <Avatar name={sender.name} src={sender.avatarUrl} size="sm" /> : null}
      <div className="is-msg__col">
        {!mine && showSender && sender ? <span className="is-msg__who">{sender.name}</span> : null}
        <div className="is-bubble">{recalled ? t('ui.chat.recalled') : text}</div>
        <span className="is-msg__meta">
          {formatTime(time)}
          {mine && seen ? ` · ${t('ui.chat.seen')}` : null}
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

/** Tin hệ thống căn giữa ("… đã thêm … vào nhóm"). */
export function SystemMessage({ children }: { children: ReactNode }) {
  return <p className="is-sysmsg">{children}</p>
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

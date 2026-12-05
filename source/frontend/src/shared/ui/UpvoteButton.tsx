import { useTranslation } from 'react-i18next'
import { cx, formatNumber } from '@/shared/format'
import { Icon } from './Icon'
import { Tooltip } from './Tooltip'

export interface UpvoteButtonProps {
  /** Đã upvote: icon tô đặc, `aria-pressed`. */
  pressed: boolean
  count: number
  /** Nội dung của chính mình (BR-M12-03) — kèm lý do trong tooltip. */
  disabled?: boolean
  disabledReason?: string
  /** Guest bấm: trang mở lời mời đăng nhập. */
  onToggle: () => void
  /** md: thanh thao tác của bài ("Upvote · 24"); sm: bình luận (chỉ số). */
  size?: 'md' | 'sm'
}

/** UpvoteButton (UI-KIT 4.2): chỉ có upvote, không có downvote (BR-M12-01). Icon nét dày (DD-UI-28). */
export function UpvoteButton({ pressed, count, disabled = false, disabledReason, onToggle, size = 'md' }: UpvoteButtonProps) {
  const { t } = useTranslation()
  const sm = size === 'sm'
  const button = (
    <button
      type="button"
      className={cx('is-act', !disabled && 'is-act--up', sm && 'is-act--sm')}
      aria-pressed={pressed}
      aria-label={sm ? t(pressed ? 'ui.upvote.labelOn' : 'ui.upvote.label', { count }) : undefined}
      disabled={disabled}
      onClick={onToggle}
    >
      <Icon name={pressed ? 'shift-fill' : 'shift-w600'} size={sm ? 'xs' : 'sm'} />
      <span>{sm ? formatNumber(count) : t('ui.upvote.text', { count: formatNumber(count) })}</span>
    </button>
  )
  return disabled && disabledReason ? <Tooltip content={disabledReason}>{button}</Tooltip> : button
}

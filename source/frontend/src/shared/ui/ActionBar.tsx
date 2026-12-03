import { useTranslation } from 'react-i18next'
import { formatNumber } from '@/shared/format'
import { Icon } from './Icon'
import { Anchor } from './Link'
import { UpvoteButton } from './UpvoteButton'

export interface ActionBarProps {
  upvoted: boolean
  upvotes: number
  onUpvote: () => void
  /** Bài của mình: Upvote tắt, giữ chỗ. */
  own?: boolean
  comments: number
  /** Liên kết tới khu bình luận (mặc định `#binh-luan`). */
  commentsHref?: string
  commentsLocked?: boolean
  /** Bài từ 300 từ và AI bật: nút Tóm tắt mở ngăn tóm tắt. */
  canSummarize?: boolean
  onSummarize?: () => void
  saved: boolean
  onSave: () => void
  onReport: () => void
}

/**
 * ActionBar (UI-KIT 4.2): thanh thao tác dưới bài — Upvote, Bình luận, Tóm tắt, Lưu, Báo cáo. Guest bấm thì trang
 * mở lời mời đăng nhập (truyền vào các hàm `on…`).
 */
export function ActionBar({
  upvoted,
  upvotes,
  onUpvote,
  own = false,
  comments,
  commentsHref = '#binh-luan',
  commentsLocked = false,
  canSummarize = false,
  onSummarize,
  saved,
  onSave,
  onReport,
}: ActionBarProps) {
  const { t } = useTranslation()
  return (
    <div className="is-actions" role="group" aria-label={t('ui.actions.label')}>
      <UpvoteButton pressed={upvoted} count={upvotes} onToggle={onUpvote} disabled={own} disabledReason={own ? t('ui.upvote.own') : undefined} />
      <Anchor className="is-act" href={commentsHref}>
        <Icon name={commentsLocked ? 'lock' : 'chat_bubble'} size="sm" />
        <span>
          {t('ui.actions.comments', { count: formatNumber(comments) })}
          {commentsLocked ? ` · ${t('ui.actions.locked')}` : null}
        </span>
      </Anchor>
      {canSummarize ? (
        <button type="button" className="is-act" aria-haspopup="dialog" onClick={onSummarize}>
          <Icon name="summarize" size="sm" />
          <span>{t('ui.actions.summarize')}</span>
        </button>
      ) : null}
      <button type="button" className="is-act" aria-pressed={saved} onClick={onSave}>
        <Icon name={saved ? 'bookmark-fill' : 'bookmark'} size="sm" />
        <span>{saved ? t('ui.actions.saved') : t('ui.actions.save')}</span>
      </button>
      <button type="button" className="is-act is-act--end" onClick={onReport}>
        <Icon name="flag" size="sm" />
        <span>{t('ui.actions.report')}</span>
      </button>
    </div>
  )
}

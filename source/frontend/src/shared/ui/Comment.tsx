import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { cx, formatDateTime, formatNumber } from '@/shared/format'
import { Avatar } from './Avatar'
import { Icon } from './Icon'
import { Anchor } from './Link'
import type { PostAuthor } from './PostMeta'
import { UpvoteButton } from './UpvoteButton'

export interface CommentProps {
  /** Id bình luận — neo `#c-{id}`. */
  id: string | number
  /** `null`: "[Người dùng đã xóa]". */
  author: PostAuthor | null
  /** Nhãn "Tác giả" cạnh tên khi là tác giả bài. */
  isPostAuthor?: boolean
  time: string
  edited?: boolean
  /** Dòng trích khi trả lời: "Tên: đoạn đầu…". */
  quote?: string | null
  /** Nội dung (RichText kind="comment"). */
  children: ReactNode
  upvoted?: boolean
  upvotes?: number
  onUpvote?: () => void
  /** Bình luận của mình: Upvote tắt. */
  own?: boolean
  onReply?: () => void
  /** Tắt khi bình luận bị khóa. */
  canReply?: boolean
  /** Menu "…" (Sửa, Xóa, Báo cáo) — nhãn nút nêu tên tác giả. */
  menu?: ReactNode
  /** Bình luận đã bị gỡ: chữ nghiêng thay nội dung, không có thao tác. */
  removed?: boolean
  /** Các trả lời (cấp 2). */
  replies?: ReactNode
}

/** Danh sách bình luận (`role="list"`). */
export function CommentList({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div role="list" aria-label={label}>
      {children}
    </div>
  )
}

/** Comment (UI-KIT 4.2): một bình luận, hai cấp; trả lời có dòng trích (SCR-M04-01). */
export function Comment({
  id,
  author,
  isPostAuthor = false,
  time,
  edited = false,
  quote,
  children,
  upvoted = false,
  upvotes = 0,
  onUpvote,
  own = false,
  onReply,
  canReply = true,
  menu,
  removed = false,
  replies,
}: CommentProps) {
  const { t } = useTranslation()
  const name = author?.displayName ?? t('ui.user.deleted')
  return (
    <div className={cx('is-comment', removed && 'is-comment--removed')} role="listitem" id={`c-${id}`}>
      {author ? <Avatar name={author.displayName} src={author.avatarUrl} size="sm" /> : <Avatar deleted size="sm" />}
      <div>
        <div className="is-comment__head">
          {author ? (
            <Anchor className="is-comment__name" href={`/u/${author.username}`}>
              {name}
            </Anchor>
          ) : (
            <span className="is-comment__name">{name}</span>
          )}
          {isPostAuthor ? <span className="is-status">{t('ui.comment.postAuthor')}</span> : null}
          <span>{formatDateTime(time)}</span>
          {edited ? <span>· {t('ui.post.edited')}</span> : null}
        </div>
        {quote && !removed ? <p className="is-quote">{quote}</p> : null}
        {removed ? <p className="is-comment__body">{t('ui.comment.removed')}</p> : <div className="is-comment__body">{children}</div>}
        {removed ? null : (
          <div className="is-comment__actions">
            {onUpvote ? (
              <UpvoteButton size="sm" pressed={upvoted} count={upvotes} onToggle={onUpvote} disabled={own} disabledReason={own ? t('ui.upvote.ownComment') : undefined} />
            ) : (
              <span className="is-act is-act--sm">
                <Icon name="shift-w600" size="xs" />
                <span>{formatNumber(upvotes)}</span>
              </span>
            )}
            {onReply && canReply ? (
              <button type="button" className="is-act is-act--sm" onClick={onReply}>
                <Icon name="reply" size="xs" />
                <span>{t('ui.comment.reply')}</span>
              </button>
            ) : null}
            {menu}
          </div>
        )}
        {replies ? (
          <div className="is-comment__replies" role="list">
            {replies}
          </div>
        ) : null}
      </div>
    </div>
  )
}

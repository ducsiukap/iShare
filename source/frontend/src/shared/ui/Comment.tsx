import type { ReactNode } from 'react'
import type { JSONContent } from '@tiptap/core'
import { useTranslation } from 'react-i18next'
import { cx, formatDateTime, formatNumber } from '@/shared/format'
import { Avatar } from './Avatar'
import { CommentComposer } from './CommentComposer'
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
  /** Tắt nút Trả lời (ví dụ người xem không có quyền). */
  canReply?: boolean
  /**
   * Bài bị khóa: `comments` (khóa bình luận) ẩn Trả lời; `all` (khóa toàn bộ) ẩn Trả lời và tắt Upvote.
   * Sửa bình luận của mình bị bỏ khỏi `menu` do trang dựng; Xóa vẫn dùng được (SCR-M04-01 `locked`, `locked-full`).
   */
  lock?: 'comments' | 'all' | null
  /** Lý do khi Upvote bị tắt vì khóa toàn bộ (tooltip). */
  lockReason?: string
  /**
   * Menu "…" theo người xem (trang dựng bằng `Menu`): của mình Sửa, Xóa; người khác Báo cáo (không có với bình luận
   * của Admin); Mod thêm Ẩn bình luận; Owner/Group Mod của nhóm thêm Gỡ khỏi nhóm. Nhãn nút nêu tên tác giả.
   */
  menu?: ReactNode
  /** Bình luận đã bị gỡ do vi phạm: chữ nghiêng thay nội dung, không có thao tác. */
  removed?: boolean
  /** Tác giả đã xóa bình luận: dấu "[Bình luận đã bị xóa]", không đầu dòng, không Trả lời; các trả lời vẫn hiện. */
  deleted?: boolean
  /** Đang sửa: thay nội dung bằng CommentComposer (đếm từ, Lưu, Hủy). */
  editing?: { initialContent: JSONContent; onSubmit: (content: JSONContent) => void; onCancel: () => void; busy?: boolean } | null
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
  lock = null,
  lockReason,
  menu,
  removed = false,
  deleted = false,
  editing = null,
  replies,
}: CommentProps) {
  const { t } = useTranslation()
  const name = author?.displayName ?? t('ui.user.deleted')
  const repliesBlock = replies ? (
    <div className="is-comment__replies" role="list">
      {replies}
    </div>
  ) : null
  if (deleted) {
    return (
      <div className="is-comment" role="listitem" id={`c-${id}`}>
        <Avatar deleted size="sm" />
        <div>
          <p className="is-comment__body is-muted app-italic">{t('ui.comment.deleted')}</p>
          {repliesBlock}
        </div>
      </div>
    )
  }
  if (editing) {
    return (
      <div role="listitem" id={`c-${id}`}>
        <CommentComposer
          mode="edit"
          viewer={author ? { displayName: author.displayName, avatarUrl: author.avatarUrl } : undefined}
          initialContent={editing.initialContent}
          onSubmit={editing.onSubmit}
          onCancel={editing.onCancel}
          busy={editing.busy}
        />
        {repliesBlock}
      </div>
    )
  }
  const upvoteBlocked = own || lock === 'all'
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
              <UpvoteButton
                size="sm"
                pressed={upvoted}
                count={upvotes}
                onToggle={onUpvote}
                disabled={upvoteBlocked}
                disabledReason={own ? t('ui.upvote.ownComment') : lock === 'all' ? lockReason : undefined}
              />
            ) : (
              <span className="is-act is-act--sm">
                <Icon name="shift-w600" size="xs" />
                <span>{formatNumber(upvotes)}</span>
              </span>
            )}
            {onReply && canReply && !lock ? (
              <button type="button" className="is-act is-act--sm" onClick={onReply}>
                <Icon name="reply" size="xs" />
                <span>{t('ui.comment.reply')}</span>
              </button>
            ) : null}
            {menu}
          </div>
        )}
        {repliesBlock}
      </div>
    </div>
  )
}

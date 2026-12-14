import type { ReactNode } from 'react'
import type { JSONContent } from '@tiptap/core'
import { useTranslation } from 'react-i18next'
import { GradeLabel } from './GradeLabel'
import { Link } from './Link'
import { PostMeta, type PostAuthor } from './PostMeta'
import { RichText } from './RichText'
import { Tag } from './Tag'
import { TopicChip } from './TopicChip'

export interface PostBodyProps {
  title: string
  /** `null`: bài ẩn danh. */
  author: PostAuthor | null
  time: string
  /** Bài đã sửa: "(đã chỉnh sửa) Xem lịch sử". */
  historyHref?: string | null
  topics: Array<{ name: string; href: string }>
  grade?: 10 | 11 | 12 | null
  tags: string[]
  /** Nội dung JSON của Tiptap. */
  content: JSONContent | null
  /** Nhãn trạng thái (Chờ duyệt, Bị ẩn…) cạnh dòng meta. */
  status?: ReactNode
  actions?: ReactNode
  /** Phần dưới nội dung: đính kèm, bình chọn. */
  children?: ReactNode
}

/**
 * PostBody (UI-KIT 4.2): thân bài ở trang chi tiết (SCR-M03-02). Tiêu đề bài là `h1` của trang; H1–H3 trong bài
 * hiển thị `h2`–`h4` (QF-17); bảng, công thức khối, khối code cuộn trong khung riêng (QF-12, QF-14).
 */
export function PostBody({ title, author, time, historyHref, topics, grade, tags, content, status, actions, children }: PostBodyProps) {
  const { t } = useTranslation()
  return (
    <article className="is-post">
      <h1 className="is-post__title">{title}</h1>
      <div className="app-post-meta">
        <PostMeta author={author} time={time} showUsername>
          {historyHref ? (
            <span>
              · {t('ui.post.edited')} <Link href={historyHref}>{t('ui.post.history')}</Link>
            </span>
          ) : null}
          {status}
        </PostMeta>
        {actions}
      </div>
      <div className="is-chips app-post-taxonomy">
        {topics.map((topic) => (
          <TopicChip key={topic.href} name={topic.name} href={topic.href} />
        ))}
        {grade ? <GradeLabel grade={grade} /> : null}
        {tags.map((tag) => (
          <Tag key={tag} name={tag} />
        ))}
      </div>
      <RichText content={content} kind="post" className="is-prose" />
      {children}
    </article>
  )
}

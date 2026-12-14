import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { formatNumber } from '@/shared/format'
import { GradeLabel } from './GradeLabel'
import { Icon } from './Icon'
import { Anchor } from './Link'
import { PostMeta, type PostAuthor } from './PostMeta'
import { Tag } from './Tag'
import { TopicChip } from './TopicChip'

export interface PostCardProps {
  feedPostId?: number
  title: string
  href: string
  excerpt?: string | null
  /** `null`: bài ẩn danh. */
  author: PostAuthor | null
  time: string
  timePrefix?: string
  grade?: 10 | 11 | 12 | null
  /** Dòng "trong {nhóm}". */
  group?: { name: string; href: string } | null
  topics: Array<{ name: string; href: string }>
  tags: string[]
  upvotes: number
  comments: number
  /** Nhãn trạng thái (Nháp, Chờ duyệt…) — StatusLabel. */
  status?: ReactNode
  /** Cấp tiêu đề theo ngữ cảnh (QF-17): 2 khi danh sách nằm ngay dưới `h1`, 3 trong mục có `h2`. */
  headingLevel?: 2 | 3
}

/** PostCard (UI-KIT 4.2): thẻ bài trong bảng tin, kết quả tìm kiếm, hồ sơ, trang nhóm (đặt trong `is-feed`). */
export function PostCard({ feedPostId, title, href, excerpt, author, time, timePrefix, grade, group, topics, tags, upvotes, comments, status, headingLevel = 2 }: PostCardProps) {
  const { t } = useTranslation()
  const H = headingLevel === 2 ? 'h2' : 'h3'
  return (
    <article className="is-postcard" data-feed-post={feedPostId}>
      <PostMeta author={author} time={time} timePrefix={timePrefix}>
        {grade ? <GradeLabel grade={grade} /> : null}
        {group ? (
          <span>
            {' · '}
            {t('ui.post.inGroup')}{' '}
            <Anchor className="is-meta__name" href={group.href}>
              {group.name}
            </Anchor>
          </span>
        ) : null}
        {status}
      </PostMeta>
      <H className="is-postcard__title">
        <Anchor href={href}>{title}</Anchor>
      </H>
      {excerpt ? <p className="is-postcard__excerpt">{excerpt}</p> : null}
      <div className="is-postcard__foot">
        <div className="is-chips">
          {topics.map((topic) => (
            <TopicChip key={topic.href} name={topic.name} href={topic.href} />
          ))}
          {tags.map((tag) => (
            <Tag key={tag} name={tag} />
          ))}
        </div>
        <div className="is-stats">
          <span className="is-stat is-stat--up">
            <Icon name="shift-w600" size="xs" />
            <span>
              {formatNumber(upvotes)}
              <span className="is-sr"> {t('ui.post.upvotesSr')}</span>
            </span>
          </span>
          <span className="is-stat">
            <Icon name="chat_bubble" size="xs" />
            <span>
              {formatNumber(comments)}
              <span className="is-sr"> {t('ui.post.commentsSr')}</span>
            </span>
          </span>
        </div>
      </div>
    </article>
  )
}

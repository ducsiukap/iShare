import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { formatDateTime } from '@/shared/format'
import { Avatar } from './Avatar'
import { Anchor } from './Link'

export interface PostAuthor {
  displayName: string
  username: string
  avatarUrl?: string | null
}

export interface PostMetaProps {
  /** `null`: bài ẩn danh. */
  author: PostAuthor | null
  /** Thời điểm hiển thị (ISO). */
  time: string
  /** Chữ đứng trước thời điểm ("Sửa lúc"), mặc định không có. */
  timePrefix?: string
  /** Hiện @username cạnh tên (trang chi tiết). */
  showUsername?: boolean
  /** Phần thêm cuối dòng: Lớp, "trong {nhóm}", "(đã chỉnh sửa) Xem lịch sử", trạng thái Nháp… */
  children?: ReactNode
}

/** Dòng meta của bài: avatar, tác giả (hoặc Ẩn danh), thời điểm. Dùng trong PostCard và PostBody. */
export function PostMeta({ author, time, timePrefix, showUsername = false, children }: PostMetaProps) {
  const { t } = useTranslation()
  return (
    <div className="is-meta">
      {author ? <Avatar name={author.displayName} src={author.avatarUrl} size="sm" /> : <Avatar anonymous size="sm" />}
      {author ? (
        <Anchor className="is-meta__name" href={`/u/${author.username}`}>
          {author.displayName}
        </Anchor>
      ) : (
        <span className="is-meta__name">{t('ui.avatar.anonymous')}</span>
      )}
      {author && showUsername ? <span>@{author.username}</span> : null}
      <span>·</span>
      <span>{timePrefix ? `${timePrefix} ${formatDateTime(time)}` : formatDateTime(time)}</span>
      {children}
    </div>
  )
}

import { useTranslation } from 'react-i18next'

export interface SkeletonProps {
  variant?: 'line' | 'title' | 'avatar'
  /** CSS width, ví dụ `'70%'`. */
  width?: string
}

/** Skeleton (UI-KIT 4.9): khối giữ chỗ khi đang tải — luôn `aria-hidden`. */
export function Skeleton({ variant = 'line', width }: SkeletonProps) {
  return <span className={`is-skel is-skel--${variant}`} style={width ? { width } : undefined} aria-hidden="true" />
}

/** Danh sách bài đang tải: vùng `aria-busy` + chữ ẩn "Đang tải…". */
export function SkeletonPostList({ count = 3 }: { count?: number }) {
  const { t } = useTranslation()
  return (
    <div className="is-feed" aria-busy="true">
      <span className="is-sr">{t('ui.loading')}</span>
      {Array.from({ length: count }, (_, i) => (
        <div key={i} className="is-postcard" aria-hidden="true">
          <div className="is-row">
            <Skeleton variant="avatar" />
            <Skeleton width="220px" />
          </div>
          <Skeleton variant="title" width="70%" />
          <Skeleton width="100%" />
          <Skeleton width="85%" />
        </div>
      ))}
    </div>
  )
}

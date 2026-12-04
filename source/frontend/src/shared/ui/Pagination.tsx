import { useTranslation } from 'react-i18next'
import { Button } from './Button'
import { Icon } from './Icon'
import { pageItems } from './utils'

export interface PaginationProps {
  /** Trang hiện tại, đếm từ 0 (khớp `page` của API, ARCH-001 §6.4). */
  page: number
  totalPages: number
  onPage: (page: number) => void
}

/** Pagination (UI-KIT 4.8): phân trang bảng quản trị — `<nav aria-label="Phân trang">`. */
export function Pagination({ page, totalPages, onPage }: PaginationProps) {
  const { t } = useTranslation()
  if (totalPages <= 1) return null
  return (
    <nav className="is-pager" aria-label={t('ui.pagination.label')}>
      <button type="button" className="is-page" disabled={page <= 0} aria-label={t('ui.pagination.prev')} onClick={() => onPage(page - 1)}>
        <Icon name="chevron_left" size="sm" />
      </button>
      {pageItems(page, totalPages).map((p, i) =>
        p === null ? (
          <span key={`gap-${i}`} className="is-muted">
            …
          </span>
        ) : (
          <button
            key={p}
            type="button"
            className="is-page"
            aria-current={p === page ? 'page' : undefined}
            onClick={() => onPage(p)}
          >
            {p + 1}
          </button>
        ),
      )}
      <button
        type="button"
        className="is-page"
        disabled={page >= totalPages - 1}
        aria-label={t('ui.pagination.next')}
        onClick={() => onPage(page + 1)}
      >
        <Icon name="chevron_right" size="sm" />
      </button>
    </nav>
  )
}

export interface LoadMoreProps {
  /** Nhãn nút, ví dụ "Tải thêm bài". */
  label: string
  loading: boolean
  /** Hết dữ liệu (`nextCursor = null`). */
  done: boolean
  /** Chữ khi đã hết, ví dụ "Đã hiện tất cả kết quả". */
  doneText?: string
  onLoadMore: () => void
}

/** Nút "Tải thêm" cho danh sách cuộn theo cursor. Sau khi tải, trang nên đưa focus vào mục mới đầu tiên. */
export function LoadMore({ label, loading, done, doneText, onLoadMore }: LoadMoreProps) {
  const { t } = useTranslation()
  if (done) return doneText ? <span className="is-small is-muted">{doneText}</span> : null
  return (
    <div className="is-more">
      <Button busy={loading} onClick={onLoadMore}>
        {loading ? t('ui.loading') : label}
      </Button>
    </div>
  )
}

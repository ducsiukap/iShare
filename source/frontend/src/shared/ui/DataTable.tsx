import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { cx } from '@/shared/format'
import { Icon } from './Icon'

export interface Column<T> {
  key: string
  header: string
  render: (row: T) => ReactNode
  /** Cột số: căn phải. */
  numeric?: boolean
  sortable?: boolean
  /** Cắt chữ dài bằng "…". */
  truncate?: boolean
  /** Chữ đậm (mã vụ…). */
  strong?: boolean
}

export interface SortState {
  key: string
  dir: 'asc' | 'desc'
}

export interface DataTableProps<T> {
  /** Tiêu đề bảng cho trình đọc màn hình (`caption` ẩn). */
  caption: string
  columns: Column<T>[]
  rows: T[]
  rowKey: (row: T) => string | number
  sort?: SortState
  onSortChange?: (sort: SortState) => void
  /** Dòng đang chọn (`aria-selected`). */
  selectedKey?: string | number
  onRowClick?: (row: T) => void
  /** Mật độ vừa (khu người dùng); mặc định gọn (khu kiểm duyệt, DD-UI-30). */
  density?: 'compact' | 'regular'
  /** Chân bảng: tổng số dòng + Pagination. */
  footer?: ReactNode
  emptyState?: ReactNode
  loading?: boolean
}

/** DataTable (UI-KIT 4.7): `<table>` thật có `caption`, `th scope="col"`, nút sắp xếp trong `th`; cuộn ngang trong khung. */
export function DataTable<T>({
  caption,
  columns,
  rows,
  rowKey,
  sort,
  onSortChange,
  selectedKey,
  onRowClick,
  density = 'compact',
  footer,
  emptyState,
  loading = false,
}: DataTableProps<T>) {
  const { t } = useTranslation()
  return (
    <div className="is-tablebox" aria-busy={loading || undefined}>
      <table className={cx('is-table', density === 'compact' && 'is-table--compact')}>
        <caption className="is-sr">{caption}</caption>
        <thead>
          <tr>
            {columns.map((col) => {
              const active = sort?.key === col.key
              return (
                <th
                  key={col.key}
                  scope="col"
                  className={col.numeric ? 'is-num' : undefined}
                  aria-sort={active ? (sort.dir === 'asc' ? 'ascending' : 'descending') : undefined}
                >
                  {col.sortable && onSortChange ? (
                    <button
                      type="button"
                      className="is-sort"
                      onClick={() => onSortChange({ key: col.key, dir: active && sort.dir === 'desc' ? 'asc' : 'desc' })}
                    >
                      {col.header}
                      {active ? <Icon name="arrow_downward" size="xs" className={sort.dir === 'asc' ? 'app-flip' : undefined} /> : null}
                    </button>
                  ) : (
                    col.header
                  )}
                </th>
              )
            })}
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => {
            const key = rowKey(row)
            return (
              <tr
                key={key}
                aria-selected={selectedKey === undefined ? undefined : key === selectedKey}
                data-clickable={onRowClick ? true : undefined}
                onClick={
                  onRowClick
                    ? (event) => {
                        // Bấm vào liên kết, nút hay ô nhập trong dòng là việc của chính chúng, không phải mở dòng.
                        if ((event.target as HTMLElement).closest('a, button, input, select, textarea, [role="menuitem"]')) return
                        onRowClick(row)
                      }
                    : undefined
                }
              >
                {columns.map((col) => (
                  <td key={col.key} className={cx(col.numeric && 'is-num', col.truncate && 'is-trunc', col.strong && 'is-strong')}>
                    {col.render(row)}
                  </td>
                ))}
              </tr>
            )
          })}
        </tbody>
      </table>
      {!loading && rows.length === 0 ? emptyState : null}
      {loading ? <span className="is-sr">{t('ui.loading')}</span> : null}
      {footer ? <div className="is-tablefoot">{footer}</div> : null}
    </div>
  )
}

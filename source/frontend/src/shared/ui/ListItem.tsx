import type { ReactNode } from 'react'
import { cx } from '@/shared/format'
import { Anchor, Link } from './Link'

/** Khung danh sách `is-list` (`<ul>` hoặc `<ol>` khi thứ tự có nghĩa). */
export function List({ ordered = false, label, children }: { ordered?: boolean; label?: string; children: ReactNode }) {
  const Tag = ordered ? 'ol' : 'ul'
  return (
    <Tag className="is-list" aria-label={label}>
      {children}
    </Tag>
  )
}

export interface ListItemProps {
  /** Icon hoặc Avatar đầu dòng. */
  leading?: ReactNode
  title: ReactNode
  subtitle?: ReactNode
  /** Nút ở cuối dòng. Có `actions` thì chỉ tiêu đề là liên kết; không có thì cả dòng là liên kết. */
  actions?: ReactNode
  href?: string
  /** `--compact` (`row-h-sm` 38px) cho khu quản trị. */
  compact?: boolean
  /** `aria-current`, nền `primary-soft` (phiên bản đang xem…). */
  current?: boolean
}

/** ListItem (UI-KIT 4.5): một dòng `<li>` trong `List`; một liên kết chính mỗi dòng. */
export function ListItem({ leading, title, subtitle, actions, href, compact = false, current = false }: ListItemProps) {
  const classes = cx('is-li', compact && 'is-li--compact')
  const lead = leading ? <span className="is-li__lead">{leading}</span> : null
  if (href && !actions) {
    return (
      <li>
        <Anchor className={classes} href={href} aria-current={current ? 'true' : undefined}>
          {lead}
          <span className="is-li__main">
            <span className="is-li__title">{title}</span>
            {subtitle ? <span className="is-li__sub">{subtitle}</span> : null}
          </span>
        </Anchor>
      </li>
    )
  }
  return (
    <li>
      <div className={classes} aria-current={current ? 'true' : undefined}>
        {lead}
        <span className="is-li__main">
          {href ? (
            <Link href={href} quiet className="is-li__title">
              {title}
            </Link>
          ) : (
            <span className="is-li__title">{title}</span>
          )}
          {subtitle ? <span className="is-li__sub">{subtitle}</span> : null}
        </span>
        {actions ? <span className="is-li__end">{actions}</span> : null}
      </div>
    </li>
  )
}

import type { ReactNode } from 'react'
import { cx } from '@/shared/format'

export interface DescriptionItem {
  term: ReactNode
  detail: ReactNode
}

export interface DescriptionListProps {
  items: DescriptionItem[]
  /** Nhãn trên giá trị cho cột phụ hẹp (QA-F-09). */
  stack?: boolean
}

/** DescriptionList (UI-KIT 4.8): `dl`/`dt`/`dd`. */
export function DescriptionList({ items, stack = false }: DescriptionListProps) {
  return (
    <dl className={cx('is-dl', stack && 'is-dl--stack')}>
      {items.map((item, i) => (
        <div key={i} style={{ display: 'contents' }}>
          <dt>{item.term}</dt>
          <dd>{item.detail}</dd>
        </div>
      ))}
    </dl>
  )
}

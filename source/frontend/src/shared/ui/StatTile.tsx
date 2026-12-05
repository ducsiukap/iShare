import type { ReactNode } from 'react'
import { formatNumber } from '@/shared/format'

export interface StatTileProps {
  /** Có thể là tên trạng thái FR (ACTIVE, BANNED…). */
  label: string
  value: number
  /** Dòng phụ (khoảng thời gian…). */
  sub?: string
}

/** StatTile (UI-KIT 4.7): một ô số liệu ở trang Thống kê. */
export function StatTile({ label, value, sub }: StatTileProps) {
  return (
    <div className="is-tile">
      <span className="is-tile__label">{label}</span>
      <span className="is-tile__value">{formatNumber(value)}</span>
      {sub ? <span className="is-tile__sub">{sub}</span> : null}
    </div>
  )
}

/** Nhóm ô số liệu: `role="group"` có nhãn. */
export function StatTiles({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="is-tiles" role="group" aria-label={label}>
      {children}
    </div>
  )
}

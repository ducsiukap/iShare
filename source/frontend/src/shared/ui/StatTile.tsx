import type { ReactNode } from 'react'
import { formatNumber } from '@/shared/format'

export interface StatTileProps {
  /** Có thể là tên trạng thái FR (ACTIVE, BANNED…). */
  label: string
  /** Số (nhóm 0 hiện "0", FR-M15-01.11) hoặc chữ khi không có dữ liệu cho tỷ lệ ("Chưa có dữ liệu", FR-M15-02.08). */
  value: number | string
  /** Dòng phụ (khoảng thời gian…). */
  sub?: string
}

/**
 * StatTile (UI-KIT 4.7): một ô số liệu ở trang Thống kê. Khoảng không có sự kiện vẫn giữ bố cục, mọi ô hiện 0 — không
 * thay trang bằng EmptyState (FR-M15-01.11, 02.15, 03.15).
 */
export function StatTile({ label, value, sub }: StatTileProps) {
  return (
    <div className="is-tile">
      <span className="is-tile__label">{label}</span>
      <span className="is-tile__value">{typeof value === 'number' ? formatNumber(value) : value}</span>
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

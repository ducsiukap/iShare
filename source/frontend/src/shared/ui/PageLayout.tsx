import type { ReactNode } from 'react'
import { cx } from '@/shared/format'

export type PageLayoutVariant = 'three' | 'two' | 'admin' | 'admin3' | 'chat' | 'center'

export interface PageLayoutProps {
  /**
   * three: điều hướng | nội dung | cột phụ 260px (chi tiết bài, trình soạn, tìm kiếm);
   * two: giữ cùng bề rộng cột nội dung với three, để trống vị trí cột phụ;
   * admin / admin3: trong AdminShell;
   * chat: điều hướng | hộp thư 340px | cuộc trò chuyện; center: khối giữa trang (đăng nhập, đăng ký, bảo trì).
   */
  variant?: PageLayoutVariant
  /** Cột điều hướng (NavBar) — không dùng với admin/admin3/center. */
  nav?: ReactNode
  /** Cột hộp thư (chỉ `chat`). */
  inbox?: ReactNode
  /** Cột phụ `aside-w` 260px (three, admin3). */
  aside?: ReactNode
  children: ReactNode
}

/** Id của vùng nội dung chính — đích của liên kết "Bỏ qua tới nội dung chính". */
export const MAIN_ID = 'noi-dung-chinh'

/** PageLayout (UI-KIT 4.8, DD-UI-40): thứ tự mã = thứ tự đọc: điều hướng, nội dung, cột phụ. */
export function PageLayout({ variant = 'three', nav, inbox, aside, children }: PageLayoutProps) {
  if (variant === 'center') {
    return (
      <main id={MAIN_ID} tabIndex={-1} className="is-layout is-layout--center">
        {children}
      </main>
    )
  }
  return (
    <div className={cx('is-layout', variant !== 'three' && `is-layout--${variant}`)}>
      {nav}
      {variant === 'chat' ? inbox : null}
      <main id={MAIN_ID} tabIndex={-1} className="is-layout__main">
        {children}
      </main>
      {aside && (variant === 'three' || variant === 'admin3') ? <aside className="is-layout__aside">{aside}</aside> : null}
    </div>
  )
}

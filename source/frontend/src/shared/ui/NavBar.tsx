import type { ReactNode } from 'react'
import { NavLink } from 'react-router'
import { cx } from '@/shared/format'
import { Icon, type IconName } from './Icon'

export type NavEntry = { type: 'group'; label: string } | { type?: 'item'; href: string; label: string; icon: IconName; end?: boolean }

export interface NavBarProps {
  /** Nhãn của `<nav>` ("Điều hướng chính", "Khu kiểm duyệt"). */
  label: string
  items: NavEntry[]
  /** `console`: trong AdminShell, nền sẫm, có nhóm. */
  variant?: 'default' | 'console'
  /** Dòng cuối: "Chính sách và Điều khoản" (DD-UI-43). */
  footer?: ReactNode
}

/** NavBar (UI-KIT 4.8): mục hiện tại tự có `aria-current="page"` theo đường dẫn. */
export function NavBar({ label, items, variant = 'default', footer }: NavBarProps) {
  return (
    <nav className={cx('is-nav', variant === 'console' && 'is-nav--console')} aria-label={label}>
      {items.map((item) =>
        item.type === 'group' ? (
          <div key={`g-${item.label}`} className="is-nav__group">
            {item.label}
          </div>
        ) : (
          <NavLink key={item.href} to={item.href} end={item.end ?? item.href === '/'} className="is-nav__item">
            <Icon name={item.icon} size="sm" />
            {item.label}
          </NavLink>
        ),
      )}
      {footer ? <div className="is-nav__foot">{footer}</div> : null}
    </nav>
  )
}

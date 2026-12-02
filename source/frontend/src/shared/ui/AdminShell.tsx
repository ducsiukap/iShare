import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link as RouterLink } from 'react-router'
import { Icon } from './Icon'

export interface AdminShellProps {
  /** Cột menu: NavBar `variant="console"`. */
  nav: ReactNode
  /** Vị trí trang: nhóm › trang ("Kiểm duyệt › Hàng chờ báo cáo"). */
  crumb: { group: string; page: string }
  /** Cuối thanh: "Về iShare", chuông, menu tài khoản. */
  end?: ReactNode
  /** Banner toàn trang dưới thanh. */
  banner?: ReactNode
  /** Nội dung: PageLayout `admin` hoặc `admin3`. */
  children: ReactNode
}

/** AdminShell (UI-KIT 4.8, DD-UI-42, SCR-SHARED-06): khung riêng của khu kiểm duyệt và quản trị. */
export function AdminShell({ nav, crumb, end, banner, children }: AdminShellProps) {
  const { t } = useTranslation()
  return (
    <div className="is-console">
      <div className="is-console__side">
        <div className="is-console__brand">
          <RouterLink className="is-logo" to="/">
            i<span>Share</span>
          </RouterLink>
        </div>
        {nav}
      </div>
      <div className="is-console__body">
        <header className="is-console__bar">
          <nav className="is-console__where" aria-label={t('ui.console.where')}>
            <ol className="is-console__crumb">
              <li>{crumb.group}</li>
              <li>
                <Icon name="chevron_right" size="xs" />
                <span aria-current="page">{crumb.page}</span>
              </li>
            </ol>
          </nav>
          <div className="is-console__end">{end}</div>
        </header>
        {banner}
        {children}
      </div>
    </div>
  )
}

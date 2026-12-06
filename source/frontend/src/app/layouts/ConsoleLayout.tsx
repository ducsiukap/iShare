import { Outlet, useLocation } from 'react-router'
import { useTranslation } from 'react-i18next'
import { hasRole, useSession } from '@/shared/auth'
import { AdminShell, Button, NavBar, Link, type NavEntry } from '@/shared/ui'
import { consoleHiddenPages, consoleSections } from '../navigation'
import { SiteBanner } from '../SiteBanner'
import { AccountMenu } from './AccountMenu'
import { NotificationButton } from './HeaderButtons'

/** Khung khu kiểm duyệt và quản trị (SCR-SHARED-06, DD-UI-42): `/mod/*`, `/admin/*`. */
export function ConsoleLayout() {
  const { t } = useTranslation()
  const { pathname } = useLocation()
  const { role } = useSession()
  const sections = consoleSections(hasRole(role, 'ADMIN'))
  const items: NavEntry[] = sections.flatMap((s) => [{ type: 'group' as const, label: s.group }, ...s.items])
  // Vị trí trang: mục menu có đường dẫn dài nhất khớp đầu `pathname` (trang chi tiết lấy theo mục cha).
  let crumb = { group: sections[0].group, page: '' }
  let best = 0
  for (const section of sections) {
    for (const item of section.items) {
      if ((pathname === item.href || pathname.startsWith(`${item.href}/`)) && item.href.length > best) {
        best = item.href.length
        crumb = { group: section.group, page: item.label }
      }
    }
  }
  if (best === 0) {
    const hidden = consoleHiddenPages().find((h) => pathname.startsWith(h.prefix))
    if (hidden) crumb = { group: hidden.group, page: hidden.page }
  }
  return (
    <AdminShell
      nav={<NavBar label={t('console.navLabel')} variant="console" items={items} footer={<Link href="/policy">{t('nav.policy')}</Link>} />}
      crumb={crumb}
      banner={<SiteBanner />}
      end={
        <>
          <Button variant="ghost" icon="arrow_back" href="/">
            {t('console.backToSite')}
          </Button>
          <NotificationButton />
          <AccountMenu />
        </>
      }
    >
      <Outlet />
    </AdminShell>
  )
}

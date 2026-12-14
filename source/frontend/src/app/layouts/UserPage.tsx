import type { ReactNode } from 'react'
import { NavBar, PageLayout, Link } from '@/shared/ui'
import { useTranslation } from 'react-i18next'
import { mainNavItems } from '../navigation'

/** Điều hướng chính (cột trái) của mọi trang phía người dùng. */
export function MainNav() {
  const { t } = useTranslation()
  return (
    <NavBar
      label={t('nav.label')}
      items={mainNavItems()}
      footer={<Link href="/policy">{t('nav.policy')}</Link>}
    />
  )
}

export interface UserPageProps {
  /** two và three dùng cùng bề rộng nội dung. three có cột phụ 260px, chat có cột hộp thư. */
  variant?: 'two' | 'three' | 'chat'
  aside?: ReactNode
  inbox?: ReactNode
  children: ReactNode
}

/** Khung nội dung của một trang phía người dùng: NavBar + PageLayout (UI-KIT PageLayout, DD-UI-40). */
export function UserPage({ variant = 'two', aside, inbox, children }: UserPageProps) {
  return (
    <PageLayout variant={variant} nav={<MainNav />} aside={aside} inbox={inbox}>
      {children}
    </PageLayout>
  )
}

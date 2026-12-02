import { useTranslation } from 'react-i18next'
import { useLocation } from 'react-router'
import { Button, ErrorState, PageLayout, type ErrorKind } from '@/shared/ui'
import { UserPage } from '../layouts/UserPage'

/** SCR-SHARED-04 — trang lỗi chung: không tìm thấy, không có quyền, lỗi tải. */
export function ErrorPage({ kind = 'not-found' }: { kind?: Exclude<ErrorKind, 'maintenance'> }) {
  const { t } = useTranslation()
  const { pathname } = useLocation()
  const state = (
    <div className="is-feed">
      <ErrorState
        kind={kind}
        fullPage
        actions={
          kind === 'error' ? (
            <Button variant="text-primary" icon="refresh" onClick={() => window.location.reload()}>
              {t('ui.error.retry')}
            </Button>
          ) : (
            <Button variant="text-primary" href="/">
              {t('ui.error.home')}
            </Button>
          )
        }
      />
    </div>
  )
  if (pathname.startsWith('/mod') || pathname.startsWith('/admin')) return <PageLayout variant="admin">{state}</PageLayout>
  return <UserPage variant="two">{state}</UserPage>
}

/** Bắt lỗi render và lỗi tải mã trang (route `errorElement`). */
export function RouteErrorPage() {
  return <ErrorPage kind="error" />
}

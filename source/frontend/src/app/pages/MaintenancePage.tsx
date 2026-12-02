import { useTranslation } from 'react-i18next'
import { AppHeader, Button, ErrorState, PageLayout } from '@/shared/ui'

/** SCR-SHARED-03 — thay mọi trang khi bật bảo trì; chỉ tài khoản ADMIN dùng được hệ thống. */
export function MaintenancePage() {
  const { t } = useTranslation()
  return (
    <>
      <AppHeader minimal />
      <PageLayout variant="center">
        <div className="is-feed app-center-card">
          <ErrorState
            kind="maintenance"
            fullPage
            actions={
              <Button variant="text" href="/login">
                {t('ui.error.maintenance.adminLogin')}
              </Button>
            }
          />
        </div>
      </PageLayout>
    </>
  )
}

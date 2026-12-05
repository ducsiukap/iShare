import { Outlet } from 'react-router'
import { AppHeader, PageLayout } from '@/shared/ui'

/** Trang giữa màn hình (đăng nhập, đăng ký, quên mật khẩu, bị ban…): thanh chỉ có logo + PageLayout `--center`. */
export function CenterLayout() {
  return (
    <>
      <AppHeader minimal />
      <PageLayout variant="center">
        <Outlet />
      </PageLayout>
    </>
  )
}

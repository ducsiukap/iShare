import { Outlet } from 'react-router'
import { AppGate } from './AppGate'

/** Phần tử gốc của router: mọi trang đi qua AppGate (xử lý lỗi toàn cục). */
export function AppRoot() {
  return (
    <AppGate>
      <Outlet />
    </AppGate>
  )
}

import { useEffect } from 'react'
import { LogoutFeedback } from '@/features/user/components/LogoutFeedback'
import { connectSearchHistory, searchHistory } from '@/features/discovery/searchHistory'
import { authCoordinator } from '@/shared/authCoordinator'
import { Outlet } from 'react-router'
import { AppGate } from './AppGate'

/** Phần tử gốc của router: mọi trang đi qua AppGate (xử lý lỗi toàn cục). */
export function AppRoot() {
  useEffect(() => authCoordinator.registerLogoutCleanup(() => searchHistory.clearBrowserHistory()), [])
  useEffect(connectSearchHistory, [])
  return (
    <><LogoutFeedback /><AppGate>
      <Outlet />
    </AppGate></>
  )
}

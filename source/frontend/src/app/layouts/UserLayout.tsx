import { Outlet, useNavigate, useSearchParams } from 'react-router'
import { useSession } from '@/shared/auth'
import { AppHeader, SearchField } from '@/shared/ui'
import { NewMessagePopupHost } from '@/features/notification/components/NewMessagePopupHost'
import { SiteBanner } from '../SiteBanner'
import { AccountMenu } from './AccountMenu'
import { MessagesButton, NotificationButton } from './HeaderButtons'

/** Khung phía người dùng (SCR-SHARED-01): thanh trên cùng + banner toàn trang; trang tự dựng NavBar + PageLayout qua `UserPage`. */
export function UserLayout() {
  const { status } = useSession()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const guest = status !== 'ready'
  return (
    <>
      <AppHeader
        guest={guest}
        search={<SearchField defaultValue={params.get('q') ?? ''} onSubmit={(q) => navigate(`/search?q=${encodeURIComponent(q)}`)} />}
        notifications={guest ? null : <NotificationButton />}
        messages={guest ? null : <MessagesButton />}
        accountMenu={guest ? null : <AccountMenu />}
      />
      <SiteBanner />
      <Outlet />
      {guest ? null : <NewMessagePopupHost />}
    </>
  )
}

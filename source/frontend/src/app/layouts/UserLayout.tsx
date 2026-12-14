import { Outlet } from 'react-router'
import { useTranslation } from 'react-i18next'
import { useSession } from '@/shared/auth'
import { useTheme } from '@/shared/theme'
import { AppHeader, Button } from '@/shared/ui'
import { HeaderSearchBox } from '@/features/discovery/components/HeaderSearchBox'
import { NewMessagePopupHost } from '@/features/notification/components/NewMessagePopupHost'
import { SiteBanner } from '../SiteBanner'
import { AccountMenu } from './AccountMenu'
import { MessagesButton, NotificationButton } from './HeaderButtons'

/** Khung phía người dùng (SCR-SHARED-01): thanh trên cùng + banner toàn trang; trang tự dựng NavBar + PageLayout qua `UserPage`. */
export function UserLayout() {
  const { status } = useSession()
  const guest = status !== 'ready'
  const { t } = useTranslation()
  const { theme, toggleTheme } = useTheme()
  return (
    <>
      <AppHeader
        guest={guest}
        guestThemeControl={guest ? (
          <Button variant="ghost" onClick={toggleTheme}>
            {t(theme === 'dark' ? 'ui.header.lightTheme' : 'ui.header.darkTheme')}
          </Button>
        ) : null}
        search={<HeaderSearchBox />}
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

import { useEffect, useState, useSyncExternalStore } from 'react'
import { useTranslation } from 'react-i18next'
import { Button, InlineAlert } from '@/shared/ui'
import { authCoordinator } from '@/shared/authCoordinator'
import { connectLogoutFeedback, dismissLogoutFeedback, getLogoutFeedback, retryLogoutWithFeedback, subscribeLogoutFeedback } from '../logoutFeedback'
export function LogoutFeedback() {
 const { t } = useTranslation(), result = useSyncExternalStore(subscribeLogoutFeedback, getLogoutFeedback)
 const [busy, setBusy] = useState(false)
 useEffect(() => { const stop = connectLogoutFeedback(); return () => { stop(); dismissLogoutFeedback() } }, [])
 if (!result) return null
 const key = result.local === 'failed' ? 'cleanupFailed' : result.remote === 'revoked' ? 'confirmed' : 'unconfirmed'
 return <InlineAlert tone={key === 'confirmed' ? 'success' : 'warning'} title={t(`user.logout.${key}`)} actions={<>
  {authCoordinator.canRetryLogout() ? <Button busy={busy} onClick={() => { if (busy) return; setBusy(true); void retryLogoutWithFeedback().finally(() => setBusy(false)) }}>{t('user.logout.retry')}</Button> : null}
  <Button onClick={dismissLogoutFeedback}>{t('user.logout.dismiss')}</Button>
 </>} />
}

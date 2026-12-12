import { t } from '@/shared/i18n'
import { toastManager } from '@/shared/ui/toastManager'
import { logout } from '@/shared/auth'
import { authCoordinator, type LogoutResult } from '@/shared/authCoordinator'
let result: LogoutResult | null = null
let toastId: string | null = null
let retrying = false
const listeners = new Set<() => void>()
const notify = () => { for (const listener of listeners) listener() }
export const getLogoutFeedback = () => result
export const subscribeLogoutFeedback = (listener: () => void) => { listeners.add(listener); return () => { listeners.delete(listener) } }
export function dismissLogoutFeedback() {
 const id = toastId; toastId = null; result = null
 if (id) toastManager.close(id)
 authCoordinator.discardLogoutRetry(); notify()
}
export function connectLogoutFeedback() {
 return authCoordinator.subscribe(() => { if (authCoordinator.getSession().status === 'ready' && result) dismissLogoutFeedback(); else if (result) { result = { ...result }; notify() } })
}
function show(value: LogoutResult): LogoutResult {
 if (authCoordinator.getSession().status === 'ready') return { ...value, local: 'superseded' }
 if (value.local !== 'superseded') {
  result = value
  const key = value.local === 'failed' ? 'cleanupFailed' : value.remote === 'revoked' ? 'confirmed' : 'unconfirmed'
  const options = {
   description: t(`user.logout.${key}`), type: key === 'confirmed' ? 'success' : 'warning',
   timeout: key === 'confirmed' ? 5000 : 0,
   actionProps: key !== 'confirmed' && authCoordinator.canRetryLogout() ? {
    children: t('user.logout.retry'), onClick: () => {
     if (retrying) return
     retrying = true
     void retryLogoutWithFeedback().finally(() => { retrying = false })
    },
   } : undefined,
   onClose: () => dismissLogoutFeedback(),
  }
  if (toastId) toastManager.update(toastId, options)
  else toastId = toastManager.add(options)
  notify()
 }
 return value
}
/** Public feedback contains no credential; retry proof remains private in the coordinator. */
export async function logoutWithFeedback() { return show(await logout()) }
export async function retryLogoutWithFeedback() { return show(await authCoordinator.retryLogout()) }

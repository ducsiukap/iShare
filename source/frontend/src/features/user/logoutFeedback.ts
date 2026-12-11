import { logout } from '@/shared/auth'
import { authCoordinator, type LogoutResult } from '@/shared/authCoordinator'
let result: LogoutResult | null = null
const listeners = new Set<() => void>()
const notify = () => { for (const listener of listeners) listener() }
export const getLogoutFeedback = () => result
export const subscribeLogoutFeedback = (listener: () => void) => { listeners.add(listener); return () => { listeners.delete(listener) } }
export function dismissLogoutFeedback() { result = null; authCoordinator.discardLogoutRetry(); notify() }
export function connectLogoutFeedback() {
 return authCoordinator.subscribe(() => { if (authCoordinator.getSession().status === 'ready' && result) dismissLogoutFeedback(); else if (result) { result = { ...result }; notify() } })
}
function show(value: LogoutResult): LogoutResult {
 if (authCoordinator.getSession().status === 'ready') return { ...value, local: 'superseded' }
 if (value.local !== 'superseded') { result = value; notify() }
 return value
}
/** Public feedback contains no credential; retry proof remains private in the coordinator. */
export async function logoutWithFeedback() { return show(await logout()) }
export async function retryLogoutWithFeedback() { return show(await authCoordinator.retryLogout()) }

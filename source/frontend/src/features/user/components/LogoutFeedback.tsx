import { useEffect } from 'react'
import { connectLogoutFeedback, dismissLogoutFeedback } from '../logoutFeedback'

/** Root subscription only; operation feedback is rendered by the global ToastHost. */
export function LogoutFeedback() {
 useEffect(() => {
  const stop = connectLogoutFeedback()
  return () => { stop(); dismissLogoutFeedback() }
 }, [])
 return null
}

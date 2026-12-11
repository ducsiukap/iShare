import { useEffect, type ReactNode } from 'react'
import { Navigate, useLocation } from 'react-router'
import { useTranslation } from 'react-i18next'
import { PolicyConsentGate } from '@/features/user/components/PolicyConsentGate'
import { onGlobalError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { showToast } from '@/shared/ui'
import { MaintenancePage } from './pages/MaintenancePage'
import { SessionUnavailable } from './SessionUnavailable'

/** Numeric HTTP status and typed authority payloads; never branch on server message text. */
export function AppGate({ children }: { children: ReactNode }) {
  const { t } = useTranslation()
  const location = useLocation()
  const session = useSession()
  useEffect(() => onGlobalError((error) => {
    const current = authCoordinator.getSession()
    const data = error.data !== null && typeof error.data === 'object' ? error.data as Record<string, unknown> : {}
    if (error.status === 503 && data.maintenance === true) authCoordinator.markUnavailableIfEpoch(current.epoch, error)
    if ((error.status === 403 || error.status === 409) && current.user && current.epoch && data.access) {
      void authCoordinator.mergeIfEpoch({ user: current.user, access: data.access as NonNullable<typeof current.access> }, current.epoch)
    }
    if (error.status === 429) showToast({ message: t('errors.RATE_LIMITED'), tone: 'warning' })
    if (error.status === 403 && data.featureDisabled === true) showToast({ message: t('errors.FEATURE_DISABLED'), tone: 'info' })
  }), [t])

  const recovery = ['/login', '/forgot-password', '/reset-password', '/reactivate'].includes(location.pathname)
  // Public legal reading remains available in every account lane and during outages/maintenance.
  if (location.pathname === '/policy' || location.pathname === '/verify-email' || location.pathname === '/reset-password') return children
  if (!recovery && session.maintenance) return <MaintenancePage />
  if (session.status === 'loading') return null
  if (session.status === 'unavailable' && !recovery) return <SessionUnavailable />
  if (session.status === 'ready') {
    const target = { VERIFY_EMAIL: '/register/verify', SETUP: '/register/setup', BANNED: '/banned' }[session.access?.destination as 'VERIFY_EMAIL' | 'SETUP' | 'BANNED']
    if (target && location.pathname !== target) return <Navigate to={target} replace />
    if (session.access?.destination === 'POLICY') return <PolicyConsentGate />
  }
  return children
}

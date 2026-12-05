import { useEffect, useState, type ReactNode } from 'react'
import { useLocation, useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { PolicyConsentGate } from '@/features/user/components/PolicyConsentGate'
import { ApiError, onGlobalError } from '@/shared/api'
import { clearSession } from '@/shared/auth'
import { useSseEvent } from '@/shared/sse'
import { showToast } from '@/shared/ui'
import { MaintenancePage } from './pages/MaintenancePage'

type Gate = 'none' | 'maintenance' | 'policy'

/**
 * Xử lý tập trung các mã lỗi toàn cục (ARCH-001 §6.5, §7.4): bảo trì, bị ban, chưa xong đăng ký,
 * chính sách mới, hết phiên, giới hạn tần suất, tính năng tắt; và sự kiện SSE `session.revoked`.
 */
export function AppGate({ children }: { children: ReactNode }) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const location = useLocation()
  const [gate, setGate] = useState<Gate>('none')

  useEffect(
    () =>
      onGlobalError((error: ApiError) => {
        switch (error.code) {
          case 'MAINTENANCE':
            setGate('maintenance')
            break
          case 'ACCOUNT_BANNED':
            navigate('/banned', { replace: true })
            break
          case 'ONBOARDING_REQUIRED':
            navigate(error.extra.step === 'SETUP' ? '/register/setup' : '/register/verify', { replace: true })
            break
          case 'POLICY_CONSENT_REQUIRED':
            setGate('policy')
            break
          case 'UNAUTHENTICATED': {
            clearSession()
            const next = encodeURIComponent(window.location.pathname + window.location.search)
            navigate(`/login?next=${next}`, { replace: true })
            break
          }
          case 'RATE_LIMITED':
            showToast({ message: t('errors.RATE_LIMITED'), tone: 'warning' })
            break
          case 'FEATURE_DISABLED':
            showToast({ message: t('errors.FEATURE_DISABLED'), tone: 'info' })
            break
        }
      }),
    [navigate, t],
  )

  useSseEvent<{ reason?: string }>('session.revoked', () => {
    clearSession()
    navigate('/login', { replace: true })
  })

  if (gate === 'maintenance' && location.pathname !== '/login') return <MaintenancePage />
  if (gate === 'policy') return <PolicyConsentGate onAccepted={() => setGate('none')} />
  return children
}

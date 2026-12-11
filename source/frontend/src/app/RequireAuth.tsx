import type { ReactNode } from 'react'
import { Navigate, useLocation } from 'react-router'
import { accessDestination } from '@/features/user/accessRouter'
import { hasRole, useSession } from '@/shared/auth'
import type { RouteGuard } from './routeTypes'
import { ErrorPage } from './pages/ErrorPage'
import { SessionUnavailable } from './SessionUnavailable'

/**
 * Chặn trang theo guard (ARCH-001 §7.4): chưa đăng nhập → `/login?next=…`; thiếu vai trò → trang lỗi
 * "không có quyền"; trang chỉ dành cho khách tự về `/` khi đã có phiên.
 */
export function RequireAuth({ guard, children }: { guard: RouteGuard; children: ReactNode }) {
  const { status, role, access } = useSession()
  const location = useLocation()
  if (guard === 'public') return children
  if (status === 'loading') return null
  if (guard === 'guest') return status === 'ready' ? <Navigate to={accessDestination(access?.destination ?? 'APP', new URLSearchParams(location.search).get('next'))} replace /> : children
  if (status === 'unavailable') return <SessionUnavailable />
  if (status !== 'ready') {
    const next = encodeURIComponent(location.pathname + location.search)
    return <Navigate to={`/login?next=${next}`} replace />
  }
  if ((guard === 'MODERATOR' || guard === 'ADMIN') && !hasRole(role, guard)) return <ErrorPage kind="forbidden" />
  return children
}

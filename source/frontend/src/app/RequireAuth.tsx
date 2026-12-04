import type { ReactNode } from 'react'
import { Navigate, useLocation } from 'react-router'
import { hasRole, useSession } from '@/shared/auth'
import type { RouteGuard } from './routeTypes'
import { ErrorPage } from './pages/ErrorPage'

/**
 * Chặn trang theo guard (ARCH-001 §7.4): chưa đăng nhập → `/login?next=…`; thiếu vai trò → trang lỗi
 * "không có quyền"; trang chỉ dành cho khách tự về `/` khi đã có phiên.
 */
export function RequireAuth({ guard, children }: { guard: RouteGuard; children: ReactNode }) {
  const { status, role } = useSession()
  const location = useLocation()
  if (guard === 'public') return children
  if (status === 'loading') return null
  if (guard === 'guest') return status === 'authenticated' ? <Navigate to="/" replace /> : children
  if (status !== 'authenticated') {
    const next = encodeURIComponent(location.pathname + location.search)
    return <Navigate to={`/login?next=${next}`} replace />
  }
  if ((guard === 'MODERATOR' || guard === 'ADMIN') && !hasRole(role, guard)) return <ErrorPage kind="forbidden" />
  return children
}

import { lazy } from 'react'
import type { AppRoute } from '@/app/routeTypes'

/** Đường dẫn trang của feature `administration` (ARCH-001 §7.5, routes.md). Guard `MODERATOR` = Mod hoặc Admin. */
export const routes: AppRoute[] = [
  { paths: ['/mod/review'], screen: 'SCR-M03-05', layout: 'console', guard: 'MODERATOR', page: lazy(() => import('./pages/ModReviewQueuePage')) },
  { paths: ['/mod/reports'], screen: 'SCR-M08-02', layout: 'console', guard: 'MODERATOR', page: lazy(() => import('./pages/ModReportsPage')) },
  { paths: ['/mod/reports/:id'], screen: 'SCR-M08-03', layout: 'console', guard: 'MODERATOR', page: lazy(() => import('./pages/ModReportCasePage')) },
  { paths: ['/mod/logs'], screen: 'SCR-M08-06', layout: 'console', guard: 'MODERATOR', page: lazy(() => import('./pages/ModerationLogPage')) },
  { paths: ['/mod/users/:id'], screen: 'SCR-M08-07', layout: 'console', guard: 'MODERATOR', page: lazy(() => import('./pages/ModUserSanctionsPage')) },
  // Tài khoản BANNED chỉ vào /banned và /appeals/new?ref={lệnh ban hiện hành}; API trả ACCOUNT_BANNED cho mọi trang
  // khác và AppGate chuyển về /banned (routes.md SCR-SHARED-05, SCR-M09-01, SCR-M09-02).
  { paths: ['/appeals/new'], screen: 'SCR-M09-01', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/NewAppealPage')) },
  { paths: ['/appeals', '/appeals/:id'], screen: 'SCR-M09-02', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/MyAppealsPage')) },
  { paths: ['/mod/appeals'], screen: 'SCR-M09-03', layout: 'console', guard: 'MODERATOR', page: lazy(() => import('./pages/ModAppealsPage')) },
  { paths: ['/mod/appeals/:id'], screen: 'SCR-M09-04', layout: 'console', guard: 'MODERATOR', page: lazy(() => import('./pages/ModAppealDetailPage')) },
  { paths: ['/admin/users'], screen: 'SCR-M10-01', layout: 'console', guard: 'ADMIN', page: lazy(() => import('./pages/AdminUsersPage')) },
  { paths: ['/admin/settings'], screen: 'SCR-M10-04', layout: 'console', guard: 'ADMIN', page: lazy(() => import('./pages/AdminSettingsPage')) },
  { paths: ['/admin/banner'], screen: 'SCR-M10-05', layout: 'console', guard: 'ADMIN', page: lazy(() => import('./pages/AdminBannerPage')) },
  { paths: ['/admin/logs'], screen: 'SCR-M10-06', layout: 'console', guard: 'ADMIN', page: lazy(() => import('./pages/AdminLogPage')) },
]

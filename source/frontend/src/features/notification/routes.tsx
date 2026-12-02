import { lazy } from 'react'
import type { AppRoute } from '@/app/routeTypes'

/** Đường dẫn trang của feature `notification` (ARCH-001 §7.5, routes.md). Guard `MODERATOR` = Mod hoặc Admin. */
export const routes: AppRoute[] = [
  { paths: ['/notifications'], screen: 'SCR-M07-02', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/NotificationsPage')) },
]

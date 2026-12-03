import { lazy } from 'react'
import type { AppRoute } from '@/app/routeTypes'

/** Đường dẫn trang của feature `discovery` (ARCH-001 §7.5, routes.md). Guard `MODERATOR` = Mod hoặc Admin. */
export const routes: AppRoute[] = [
  { paths: ['/'], screen: 'SCR-M14-01', layout: 'user', guard: 'public', page: lazy(() => import('./pages/HomeFeedPage')) },
  { paths: ['/search'], screen: 'SCR-M06-02', layout: 'user', guard: 'public', page: lazy(() => import('./pages/SearchPage')) },
]

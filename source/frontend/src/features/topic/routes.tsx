import { lazy } from 'react'
import type { AppRoute } from '@/app/routeTypes'

/** Đường dẫn trang của feature `topic` (ARCH-001 §7.5, routes.md). Guard `MODERATOR` = Mod hoặc Admin. */
export const routes: AppRoute[] = [
  { paths: ['/topics'], screen: 'SCR-M05-01', layout: 'user', guard: 'public', page: lazy(() => import('./pages/TopicsPage')) },
  { paths: ['/admin/topics'], screen: 'SCR-M05-02', layout: 'console', guard: 'ADMIN', page: lazy(() => import('./pages/AdminTopicsPage')) },
  { paths: ['/mod/tags'], screen: 'SCR-M05-04', layout: 'console', guard: 'MODERATOR', page: lazy(() => import('./pages/ModTagsPage')) },
]

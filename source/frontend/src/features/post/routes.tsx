import { lazy } from 'react'
import type { AppRoute } from '@/app/routeTypes'

/** Đường dẫn trang của feature `post` (ARCH-001 §7.5, routes.md). Guard `MODERATOR` = Mod hoặc Admin. */
export const routes: AppRoute[] = [
  { paths: ['/write', '/p/:id/edit'], screen: 'SCR-M03-01', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/PostEditorPage')) },
  { paths: ['/p/:id'], screen: 'SCR-M03-02', layout: 'user', guard: 'public', page: lazy(() => import('./pages/PostDetailPage')) },
  { paths: ['/p/:id/review'], screen: 'SCR-M03-02', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/PostReviewPage')) },
  { paths: ['/p/:id/history'], screen: 'SCR-M03-03', layout: 'user', guard: 'public', page: lazy(() => import('./pages/PostHistoryPage')) },
  { paths: ['/c/:id'], screen: 'SCR-M04-02', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/CommentReviewPage')) },
]

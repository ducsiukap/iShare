import { lazy } from 'react'
import type { AppRoute } from '@/app/routeTypes'

/** Đường dẫn trang của feature `group` (ARCH-001 §7.5, routes.md). Guard `MODERATOR` = Mod hoặc Admin. */
export const routes: AppRoute[] = [
  { paths: ['/groups'], screen: 'SCR-M11-01', layout: 'user', guard: 'public', page: lazy(() => import('./pages/GroupsPage')) },
  { paths: ['/groups/new'], screen: 'SCR-M11-02', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/CreateGroupPage')) },
  { paths: ['/g/:id'], screen: 'SCR-M11-03', layout: 'user', guard: 'public', page: lazy(() => import('./pages/GroupPage')) },
  { paths: ['/g/:id/members'], screen: 'SCR-M11-05', layout: 'user', guard: 'public', page: lazy(() => import('./pages/GroupMembersPage')) },
  { paths: ['/g/:id/requests'], screen: 'SCR-M11-06', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/GroupJoinRequestsPage')) },
  { paths: ['/g/:id/settings'], screen: 'SCR-M11-08', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/GroupSettingsPage')) },
  { paths: ['/g/:id/queue'], screen: 'SCR-M11-10', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/GroupQueuePage')) },
  { paths: ['/g/:id/blocked'], screen: 'SCR-M11-11', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/GroupBlocksPage')) },
]

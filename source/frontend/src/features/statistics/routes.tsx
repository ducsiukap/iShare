import { lazy } from 'react'
import type { AppRoute } from '@/app/routeTypes'

/** Đường dẫn trang của feature `statistics` (ARCH-001 §7.5, routes.md). Guard `MODERATOR` = Mod hoặc Admin. */
export const routes: AppRoute[] = [
  { paths: ['/leaderboard'], screen: 'SCR-M12-01', layout: 'user', guard: 'public', page: lazy(() => import('./pages/LeaderboardPage')) },
  { paths: ['/admin/stats/users'], screen: 'SCR-M15-01', layout: 'console', guard: 'ADMIN', page: lazy(() => import('./pages/UserStatsPage')) },
  { paths: ['/admin/stats/content'], screen: 'SCR-M15-02', layout: 'console', guard: 'ADMIN', page: lazy(() => import('./pages/ContentStatsPage')) },
  { paths: ['/admin/stats/moderation'], screen: 'SCR-M15-03', layout: 'console', guard: 'ADMIN', page: lazy(() => import('./pages/ModerationStatsPage')) },
]

import { lazy } from 'react'
import type { AppRoute } from '@/app/routeTypes'

/** Đường dẫn trang của feature `chat` (ARCH-001 §7.5, routes.md). Guard `MODERATOR` = Mod hoặc Admin. */
export const routes: AppRoute[] = [
  { paths: ['/messages'], screen: 'SCR-M16-01', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/MessagesPage')) },
  { paths: ['/messages/:id'], screen: 'SCR-M16-02', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/ConversationPage')) },
  { paths: ['/chat-invite/:code'], screen: 'SCR-M16-05', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/ChatInvitePage')) },
]

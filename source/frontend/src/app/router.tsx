import { lazy, Suspense, type ComponentType, type LazyExoticComponent } from 'react'
import { createBrowserRouter, type RouteObject } from 'react-router'
import { routes as administrationRoutes } from '@/features/administration/routes'
import { routes as chatRoutes } from '@/features/chat/routes'
import { routes as discoveryRoutes } from '@/features/discovery/routes'
import { routes as groupRoutes } from '@/features/group/routes'
import { routes as notificationRoutes } from '@/features/notification/routes'
import { routes as postRoutes } from '@/features/post/routes'
import { routes as statisticsRoutes } from '@/features/statistics/routes'
import { routes as topicRoutes } from '@/features/topic/routes'
import { routes as userRoutes } from '@/features/user/routes'
import { AppRoot } from './AppRoot'
import { CenterLayout } from './layouts/CenterLayout'
import { ConsoleLayout } from './layouts/ConsoleLayout'
import { UserLayout } from './layouts/UserLayout'
import { ErrorPage, RouteErrorPage } from './pages/ErrorPage'
import { RequireAuth } from './RequireAuth'
import type { AppRoute, RouteGuard, RouteHandle, RouteLayout } from './routeTypes'

/** Gom đường dẫn của 10 feature + trang chung (ARCH-001 §7.4). `interaction` không có trang riêng. */
const featureRoutes: AppRoute[] = [
  ...discoveryRoutes,
  ...userRoutes,
  ...topicRoutes,
  ...postRoutes,
  ...groupRoutes,
  ...chatRoutes,
  ...notificationRoutes,
  ...statisticsRoutes,
  ...administrationRoutes,
]

const appRoutes: AppRoute[] = [
  { paths: ['/banned'], screen: 'SCR-SHARED-05', layout: 'center', guard: 'public', page: lazy(() => import('./pages/BannedPage')) },
]

/** Trang xem mọi component ở hai theme — chỉ có khi chạy dev (`npm run dev`). */
const kitRoutes: AppRoute[] = import.meta.env.DEV
  ? [{ paths: ['/__kit'], screen: 'DEV-KIT', layout: 'user', guard: 'public', page: lazy(() => import('./pages/KitPage')) }]
  : []

function element(guard: RouteGuard, Page: LazyExoticComponent<ComponentType>) {
  return (
    <RequireAuth guard={guard}>
      <Suspense fallback={null}>
        <Page />
      </Suspense>
    </RequireAuth>
  )
}

function toRouteObjects(layout: RouteLayout): RouteObject[] {
  return [...featureRoutes, ...appRoutes, ...kitRoutes]
    .filter((r) => r.layout === layout)
    .flatMap((r) =>
      r.paths.map((path) => ({
        path,
        element: element(r.guard, r.page),
        handle: { screen: r.screen } satisfies RouteHandle,
      })),
    )
}

export const router = createBrowserRouter([
  {
    element: <AppRoot />,
    errorElement: <RouteErrorPage />,
    children: [
      { element: <UserLayout />, children: [...toRouteObjects('user'), { path: '*', element: <ErrorPage kind="not-found" /> }] },
      { element: <ConsoleLayout />, children: toRouteObjects('console') },
      { element: <CenterLayout />, children: toRouteObjects('center') },
    ],
  },
])

import type { ComponentType, LazyExoticComponent } from 'react'

/**
 * public: ai cũng xem; guest: chỉ khách (đã đăng nhập thì về `/`); auth: cần đăng nhập;
 * MODERATOR: Mod hoặc Admin; ADMIN: chỉ Admin (ARCH-001 §6.7). Quyền theo dữ liệu (tác giả, Owner nhóm…) do trang kiểm.
 */
export type RouteGuard = 'public' | 'guest' | 'auth' | 'MODERATOR' | 'ADMIN'

/** user: AppHeader + NavBar; console: AdminShell (`/mod/*`, `/admin/*`); center: thanh chỉ có logo + khối giữa trang. */
export type RouteLayout = 'user' | 'console' | 'center'

export interface AppRoute {
  /** Một trang có thể có nhiều đường dẫn (ví dụ `/write` và `/p/:id/edit`). */
  paths: string[]
  /** Mã màn hình trong screen-inventory.md / routes.md. */
  screen: string
  layout: RouteLayout
  guard: RouteGuard
  page: LazyExoticComponent<ComponentType>
}

/** Dữ liệu gắn vào route (`handle`) để layout đọc. */
export interface RouteHandle {
  screen: string
}

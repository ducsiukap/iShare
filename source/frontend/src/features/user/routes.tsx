import { lazy } from 'react'
import type { AppRoute } from '@/app/routeTypes'

/** Đường dẫn trang của feature `user` (ARCH-001 §7.5, routes.md). Guard `MODERATOR` = Mod hoặc Admin. */
export const routes: AppRoute[] = [
  { paths: ['/register'], screen: 'SCR-M01-01', layout: 'center', guard: 'guest', page: lazy(() => import('./pages/RegisterPage')) },
  { paths: ['/register/verify', '/verify-email'], screen: 'SCR-M01-02', layout: 'center', guard: 'public', page: lazy(() => import('./pages/VerifyEmailPage')) },
  { paths: ['/register/setup'], screen: 'SCR-M01-03', layout: 'center', guard: 'auth', page: lazy(() => import('./pages/AccountSetupPage')) },
  { paths: ['/login'], screen: 'SCR-M01-04', layout: 'center', guard: 'guest', page: lazy(() => import('./pages/LoginPage')) },
  { paths: ['/forgot-password'], screen: 'SCR-M01-05', layout: 'center', guard: 'guest', page: lazy(() => import('./pages/ForgotPasswordPage')) },
  { paths: ['/reset-password'], screen: 'SCR-M01-06', layout: 'center', guard: 'public', page: lazy(() => import('./pages/ResetPasswordPage')) },
  { paths: ['/settings'], screen: 'SCR-M01-07', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/SettingsPage')) },
  { paths: ['/reactivate'], screen: 'SCR-M01-08', layout: 'center', guard: 'guest', page: lazy(() => import('./pages/ReactivatePage')) },
  { paths: ['/policy'], screen: 'SCR-M01-09', layout: 'user', guard: 'public', page: lazy(() => import('./pages/PolicyPage')) },
  { paths: ['/u/:username'], screen: 'SCR-M02-01', layout: 'user', guard: 'public', page: lazy(() => import('./pages/ProfilePage')) },
  { paths: ['/profile/edit'], screen: 'SCR-M02-03', layout: 'user', guard: 'auth', page: lazy(() => import('./pages/EditProfilePage')) },
]

import type { IconName, NavEntry } from '@/shared/ui'
import { t } from '@/shared/i18n'

/** Điều hướng chính phía người dùng (SCR-SHARED-01). */
export function mainNavItems(): NavEntry[] {
  return [
    { href: '/', label: t('nav.home'), icon: 'home' },
    { href: '/topics', label: t('nav.topics'), icon: 'category' },
    { href: '/groups', label: t('nav.groups'), icon: 'group' },
    { href: '/leaderboard', label: t('nav.leaderboard'), icon: 'leaderboard' },
  ]
}

export interface ConsoleItem {
  href: string
  label: string
  icon: IconName
}

/** Menu khu kiểm duyệt: Mod thấy nhóm Kiểm duyệt; Admin thấy thêm nhóm Quản trị (SCR-SHARED-06, DD-UI-42). */
export function consoleSections(isAdmin: boolean): Array<{ group: string; items: ConsoleItem[] }> {
  const moderation = {
    group: t('console.moderation'),
    items: [
      { href: '/mod/reports', label: t('console.reports'), icon: 'flag' },
      { href: '/mod/review', label: t('console.review'), icon: 'rate_review' },
      { href: '/mod/appeals', label: t('console.appeals'), icon: 'gavel' },
      { href: '/mod/tags', label: t('console.tags'), icon: 'tag' },
      { href: '/mod/logs', label: t('console.modLogs'), icon: 'history' },
    ] as ConsoleItem[],
  }
  if (!isAdmin) return [moderation]
  return [
    moderation,
    {
      group: t('console.admin'),
      items: [
        { href: '/admin/users', label: t('console.users'), icon: 'manage_accounts' },
        { href: '/admin/topics', label: t('console.topics'), icon: 'category' },
        { href: '/admin/settings', label: t('console.settings'), icon: 'settings' },
        { href: '/admin/banner', label: t('console.banner'), icon: 'campaign' },
        { href: '/admin/logs', label: t('console.adminLogs'), icon: 'receipt_long' },
        { href: '/admin/stats/users', label: t('console.statsUsers'), icon: 'bar_chart' },
        { href: '/admin/stats/content', label: t('console.statsContent'), icon: 'bar_chart' },
        { href: '/admin/stats/moderation', label: t('console.statsModeration'), icon: 'bar_chart' },
      ],
    },
  ]
}

/**
 * Trang khu kiểm duyệt không có mục trên thanh điều hướng — vị trí trang lấy từ đây (DD-UI-47: Xử phạt người dùng mở từ
 * chi tiết vụ báo cáo và hồ sơ ở chế độ Mod; vị trí "Kiểm duyệt › Xử phạt người dùng").
 */
export function consoleHiddenPages(): Array<{ prefix: string; group: string; page: string }> {
  return [{ prefix: '/mod/users/', group: t('console.moderation'), page: t('console.sanctions') }]
}

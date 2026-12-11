import { logoutWithFeedback } from '@/features/user/logoutFeedback'
import type { ButtonHTMLAttributes, Ref } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { hasRole, useSession } from '@/shared/auth'
import { useTheme } from '@/shared/theme'
import { Avatar, Menu, type MenuEntry } from '@/shared/ui'

interface AvatarButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  name: string
  src: string | null
  ref?: Ref<HTMLButtonElement>
}

function AvatarButton({ name, src, ...rest }: AvatarButtonProps) {
  const { t } = useTranslation()
  return (
    <button type="button" className="is-avbtn" aria-label={t('account.menuFor', { name })} {...rest}>
      <Avatar name={name} src={src} />
    </button>
  )
}

/** Menu tài khoản trên thanh trên cùng (SCR-SHARED-01); có công tắc giao diện tối (ARCH-001 A-06). */
export function AccountMenu() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { user, role } = useSession()
  const { theme, setTheme } = useTheme()
  if (!user) return null
  const name = user.displayName ?? user.username ?? ''
  const items: MenuEntry[] = [
    ...(user.username ? [{ type: 'link' as const, label: t('account.profile'), icon: 'person' as const, href: `/u/${user.username}` }] : []),
    { type: 'link', label: t('account.settings'), icon: 'settings', href: '/settings' },
    { type: 'link', label: t('account.appeals'), icon: 'gavel', href: '/appeals' },
    ...(hasRole(role, 'MODERATOR')
      ? [{ type: 'link' as const, label: t('account.console'), icon: 'admin_panel_settings' as const, href: '/mod/reports' }]
      : []),
    { type: 'separator' },
    { type: 'checkbox', label: t('account.darkTheme'), checked: theme === 'dark', onCheckedChange: (on) => setTheme(on ? 'dark' : 'light') },
    { type: 'separator' },
    {
      type: 'item',
      label: t('account.logout'),
      icon: 'logout',
      onSelect: () => {
        void logoutWithFeedback().then((result) => {
          if (result.local !== 'superseded') navigate('/', { replace: true })
        })
      },
    },
  ]
  return (
    <Menu
      label={t('account.menu')}
      trigger={<AvatarButton name={name} src={user.avatarUrl} />}
      head={
        <>
          <div className="is-strong">{name}</div>
          {user.username ? <div className="is-small is-muted">@{user.username}</div> : null}
        </>
      }
      items={items}
    />
  )
}

import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Avatar } from './Avatar'
import { Link } from './Link'
import { StatusLabel, type StatusTone } from './StatusLabel'

export interface UserRowUser {
  displayName: string
  username: string
  avatarUrl?: string | null
  /** 10, 11, 12 — không có thì không hiện Lớp. */
  grade?: number | null
}

export interface UserRowProps {
  /** `null`: "[Người dùng đã xóa]". */
  user: UserRowUser | null
  /** Owner, Group Mod, Mod, Admin. */
  roleLabel?: string
  roleTone?: StatusTone
  /** Nhãn trạng thái thêm (ví dụ "Tài khoản đã bị khóa"). */
  status?: ReactNode
  /** Theo dõi, nhắn tin, menu "…". Nút Theo dõi dùng `aria-pressed`. */
  actions?: ReactNode
}

/** UserRow (UI-KIT 4.5): dòng người dùng trong danh sách; tên là liên kết tới hồ sơ. */
export function UserRow({ user, roleLabel, roleTone = 'neutral', status, actions }: UserRowProps) {
  const { t } = useTranslation()
  if (!user) {
    return (
      <li>
        <div className="is-li">
          <Avatar deleted />
          <span className="is-li__main">
            <span className="is-li__title is-muted">{t('ui.user.deleted')}</span>
          </span>
        </div>
      </li>
    )
  }
  const sub = user.grade ? `@${user.username} · ${t('ui.grade', { grade: user.grade })}` : `@${user.username}`
  return (
    <li>
      <div className="is-li">
        <Avatar name={user.displayName} src={user.avatarUrl} />
        <span className="is-li__main">
          <span className="is-row app-gap-2">
            <Link href={`/u/${user.username}`} quiet className="is-li__title">
              {user.displayName}
            </Link>
            {roleLabel ? <StatusLabel tone={roleTone}>{roleLabel}</StatusLabel> : null}
            {status}
          </span>
          <span className="is-li__sub">{sub}</span>
        </span>
        {actions ? <span className="is-li__end">{actions}</span> : null}
      </div>
    </li>
  )
}

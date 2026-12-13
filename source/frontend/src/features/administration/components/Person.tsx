import { useTranslation } from 'react-i18next'
import { Avatar, Link } from '@/shared/ui'
import { useSession } from '@/shared/auth'
import { canOpenRecord } from '../model'
import type { PersonRef } from '../types'

export interface PersonProps {
  person: PersonRef | null | undefined
  size?: 'sm' | 'md'
  /** Dòng `@username` dưới tên. */
  username?: boolean
}

/** Một người trên màn hình kiểm duyệt: avatar kèm tên; bấm tên để sang trang cá nhân (như Facebook). */
export function Person({ person, size = 'sm', username = false }: PersonProps) {
  const { t } = useTranslation()
  const { user } = useSession()
  if (!person || person.status === 'DELETED') {
    return (
      <span className="app-person">
        <Avatar deleted size={size} />
        <span className="is-muted">{t('ui.user.deleted')}</span>
      </span>
    )
  }
  const name = person.displayName || person.username || ''
  return (
    <span className="app-person">
      <Avatar name={name} src={person.avatarUrl} size={size} />
      <span className="is-col app-person-text">
        {canOpenRecord(user, person) ? <Link href={`/mod/users/${person.userId}`} quiet>{name}</Link> : <span>{name}</span>}
        {username && person.username ? <span className="is-tiny is-muted">@{person.username}</span> : null}
      </span>
    </span>
  )
}

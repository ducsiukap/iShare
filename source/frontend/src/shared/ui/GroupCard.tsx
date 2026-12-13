import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { formatNumber } from '@/shared/format'
import { Anchor } from './Link'
import { StatusLabel } from './StatusLabel'

export interface GroupCardProps {
  name: string
  href: string
  description?: string | null
  visibility: 'PUBLIC' | 'PRIVATE'
  memberCount?: number | null
  /** Nhóm bị Mod khóa: nhãn "Bị khóa", không có nút tham gia. */
  locked?: boolean
  /** Nút việc chính: "Tham gia" / "Gửi yêu cầu" (nhãn nói rõ việc). */
  action?: ReactNode
  /** Cấp tiêu đề theo ngữ cảnh (QF-17). */
  headingLevel?: 2 | 3
}

/** GroupCard (UI-KIT 4.5): thẻ nhóm trong Danh sách nhóm (SCR-M11-01). */
export function GroupCard({ name, href, description, visibility, memberCount, locked = false, action, headingLevel = 3 }: GroupCardProps) {
  const { t } = useTranslation()
  const H = headingLevel === 2 ? 'h2' : 'h3'
  const members =
    memberCount != null ? t('ui.group.members', { count: formatNumber(memberCount) }) : null
  return (
    <article className="is-group">
      <div className="is-row app-gap-2">
        <StatusLabel icon={visibility === 'PUBLIC' ? 'group' : 'lock'}>
          {visibility === 'PUBLIC' ? t('ui.group.public') : t('ui.group.private')}
        </StatusLabel>
      </div>
      <H className="is-group__name">
        <Anchor href={href}>{name}</Anchor>
      </H>
      {description ? <p className="is-group__desc">{description}</p> : null}
      <div className="is-group__foot">
        <span className="is-small is-muted">
          {members}
          {locked ? (
            <>
              {members ? ' · ' : null}
              <StatusLabel icon="lock">{t('ui.group.locked')}</StatusLabel>
            </>
          ) : null}
        </span>
        {locked ? null : action}
      </div>
    </article>
  )
}

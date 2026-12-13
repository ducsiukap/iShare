import { useTranslation } from 'react-i18next'
import { formatDateTime } from '@/shared/format'
import { tEnum } from '@/shared/i18n'
import { DataTable, EmptyState, SectionCard, type Column } from '@/shared/ui'
import { Person } from './Person'
import type { CaseActionRow } from '../types'

/** Những gì đã làm trong chính vụ này, để người nhận vụ sau biết (FR-M08-04). Mọi Mod, Admin xem được vụ đều thấy. */
export function CaseActionLog({ actions }: { actions: CaseActionRow[] }) {
  const { t } = useTranslation()
  const columns: Column<CaseActionRow>[] = [
    { key: 'action', header: t('administration.case.log.action'), render: (a) => tEnum('ModerationActionType', a.action) },
    { key: 'actor', header: t('administration.case.log.actor'), render: (a) => (a.actor ? <Person person={a.actor} /> : (a.actorName ?? t('ui.user.deleted'))) },
    { key: 'target', header: t('administration.case.log.target'), render: (a) => (a.target ? <Person person={a.target} /> : '—') },
    { key: 'reason', header: t('administration.case.log.reason'), render: (a) => a.reason ?? '—' },
    { key: 'at', header: t('administration.case.log.at'), render: (a) => formatDateTime(a.createdAt) },
  ]
  return (
    <SectionCard title={t('administration.case.log.title')}>
      <DataTable
        caption={t('administration.case.log.caption')}
        columns={columns}
        rows={actions}
        rowKey={(a) => `${a.createdAt}-${a.action}-${a.targetUserId ?? 0}`}
        emptyState={<EmptyState icon="history" title={t('administration.case.log.empty')} />}
      />
    </SectionCard>
  )
}

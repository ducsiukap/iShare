import { useTranslation } from 'react-i18next'
import { formatDateTime } from '@/shared/format'
import { tEnum } from '@/shared/i18n'
import { DataTable, EmptyState, SectionCard, type Column } from '@/shared/ui'
import { Person } from './Person'
import type { ResolvedCaseRow } from '../types'

/** Các vụ trước của cùng đối tượng và kết luận của chúng (BR-M08-11). */
export function CaseHistoryTable({ history }: { history: ResolvedCaseRow[] }) {
  const { t } = useTranslation()
  const columns: Column<ResolvedCaseRow>[] = [
    { key: 'id', header: t('administration.case.history.id'), strong: true, render: (h) => `#${h.caseId}` },
    { key: 'conclusion', header: t('administration.case.history.conclusion'), render: (h) => tEnum('ReportConclusion', h.conclusion) },
    { key: 'reason', header: t('administration.case.history.reason'), render: (h) => h.conclusionReason ?? '—' },
    { key: 'by', header: t('administration.case.history.by'), render: (h) => (h.concludedBy ? <Person person={h.concludedBy} /> : t('ui.user.deleted')) },
    { key: 'at', header: t('administration.case.history.at'), render: (h) => formatDateTime(h.concludedAt) },
  ]
  return (
    <SectionCard title={t('administration.case.history.title')}>
      <DataTable
        caption={t('administration.case.history.caption')}
        columns={columns}
        rows={history}
        rowKey={(h) => h.caseId}
        emptyState={<EmptyState icon="history" title={t('administration.case.history.empty')} />}
      />
    </SectionCard>
  )
}

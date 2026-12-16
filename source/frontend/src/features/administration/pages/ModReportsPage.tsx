import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { formatDateTime } from '@/shared/format'
import { tEnum } from '@/shared/i18n'
import {
  DataTable, EmptyState, ErrorState, FilterBar, Link, PageHeader, PageLayout, Pagination, Select, StatusLabel, Button,
  type Column,
} from '@/shared/ui'
import { useReportCases } from '../api'
import { Person } from '../components/Person'
import type { CaseRow, QueueFilter, ReportTargetType } from '../types'

/** SCR-M08-02 — /mod/reports. Hàng chờ báo cáo: vụ ưu tiên cao trước, hai vụ bằng điểm thì vụ mở trước đứng trước. */
export default function ModReportsPage() {
  const { t } = useTranslation()
  const [filter, setFilter] = useState<QueueFilter>({ targetType: null })
  const [page, setPage] = useState(0)
  const query = useReportCases(filter, page)
  const navigate = useNavigate()

  const columns: Column<CaseRow>[] = [
    {
      key: 'case',
      header: t('administration.reports.col.case'),
      strong: true,
      render: (row) => <Link href={`/mod/reports/${row.id}`} aria-label={t('administration.reports.caseLink', { id: row.id })}>#{row.id}</Link>,
    },
    { key: 'target', header: t('administration.reports.col.target'), render: (row) => (
      <div className="is-col">
        {row.targetType !== 'USER' ? <span>{tEnum('ReportTargetType', row.targetType)}</span> : null}
        <Person person={row.person} />
      </div>
    ) },
    { key: 'priority', header: t('administration.reports.col.priority'), numeric: true, render: (row) => row.priority },
    { key: 'count', header: t('administration.reports.col.reports'), numeric: true, render: (row) => row.reportCount },
    { key: 'openedAt', header: t('administration.reports.col.openedAt'), render: (row) => formatDateTime(row.openedAt) },
    {
      key: 'status',
      header: t('administration.reports.col.status'),
      render: (row) => (
        <span className="is-row">
          {row.banRequested ? <StatusLabel tone="danger" icon="gavel">{t('administration.reports.status.banRequest')}</StatusLabel> : null}
          {row.holdState === 'OTHER' ? (
            <>
              <StatusLabel tone="warning" icon="lock">{t('administration.reports.status.heldBy')}</StatusLabel>
              <Person person={row.holder} />
            </>
          ) : row.holdState === 'ME' ? (
            <StatusLabel tone="info" icon="lock">{t('administration.reports.status.heldByMe')}</StatusLabel>
          ) : null}
          {row.hasMeasures ? <StatusLabel icon="schedule">{t('administration.reports.status.awaiting')}</StatusLabel> : null}
        </span>
      ),
    },
  ]

  function changeType(value: string) {
    setFilter({ targetType: value === '' ? null : (value as ReportTargetType) })
    setPage(0)
  }

  const data = query.data
  return (
    <PageLayout variant="admin">
      <PageHeader title={t('administration.reports.title')} />
      <FilterBar
        label={t('administration.reports.filterLabel')}
        resultText={data ? t('administration.reports.count', { count: data.totalItems }) : undefined}
      >
        <Select
          label={t('administration.reports.targetType')}
          size="sm"
          value={filter.targetType ?? ''}
          onChange={(e) => changeType(e.target.value)}
          options={[
            { value: '', label: t('administration.reports.allTypes') },
            { value: 'USER', label: t('administration.reports.typeUser') },
            { value: 'POST', label: tEnum('ReportTargetType', 'POST') },
            { value: 'COMMENT', label: tEnum('ReportTargetType', 'COMMENT') },
          ]}
        />
      </FilterBar>
      {query.isError ? (
        <ErrorState
          kind="error"
          actions={<Button variant="text-primary" onClick={() => void query.refetch()}>{t('ui.error.retry')}</Button>}
        />
      ) : (
        <DataTable
          caption={t('administration.reports.caption')}
          columns={columns}
          rows={data?.items ?? []}
          rowKey={(row) => row.id}
          onRowClick={(row) => navigate(`/mod/reports/${row.id}`)}
          loading={query.isPending}
          emptyState={
            query.isPending ? undefined : (
              <EmptyState icon="checklist" title={t('administration.reports.empty')} description={t('administration.reports.emptyText')} />
            )
          }
          footer={data ? <Pagination page={data.page} totalPages={data.totalPages} onPage={setPage} /> : undefined}
        />
      )}
    </PageLayout>
  )
}
